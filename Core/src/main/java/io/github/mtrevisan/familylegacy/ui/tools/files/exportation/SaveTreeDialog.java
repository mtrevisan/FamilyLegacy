/**
 * Copyright (c) 2026 Mauro Trevisan
 * <p>
 * Permission is hereby granted, free of charge, to any person
 * obtaining a copy of this software and associated documentation
 * files (the "Software"), to deal in the Software without
 * restriction, including without limitation the rights to use,
 * copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the
 * Software is furnished to do so, subject to the following
 * conditions:
 * <p>
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 * <p>
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES
 * OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT
 * HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING
 * FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR
 * OTHER DEALINGS IN THE SOFTWARE.
 */
package io.github.mtrevisan.familylegacy.ui.tools.files.exportation;

import io.github.mtrevisan.familylegacy.exporter.ExportPreparer;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.preferences.AppPreferences;
import io.github.mtrevisan.familylegacy.reports.ReportPreferences;
import io.github.mtrevisan.familylegacy.search.query.SavedSearchStore;
import io.github.mtrevisan.familylegacy.temporal.TemporalDrawing;
import io.github.mtrevisan.familylegacy.temporal.TemporalSvgWriter;
import io.github.mtrevisan.familylegacy.tree.GenealogyRepository;
import io.github.mtrevisan.familylegacy.tree.chart.ChartOptions;
import io.github.mtrevisan.familylegacy.tree.chart.FamilyChart;
import io.github.mtrevisan.familylegacy.tree.chart.FamilyChartBuilder;
import io.github.mtrevisan.familylegacy.tree.chart.FamilyChartDrawing;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.TemporalPdfWriter;
import io.github.mtrevisan.familylegacy.ui.dialogs.help.ComponentsDialog;
import io.github.mtrevisan.familylegacy.ui.helpers.ComponentOrientations;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import io.github.mtrevisan.familylegacy.ui.helpers.ProgressDialog;
import io.github.mtrevisan.familylegacy.ui.helpers.SavedFileNotice;
import io.github.mtrevisan.familylegacy.util.PluginLoader;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.function.Supplier;
import java.util.stream.Collectors;


/**
 * <b>File &gt; Save Tree as...</b>: draws the family around a person (how many generations of ancestors and of descendants, which
 * collaterals, whether the partners and their parents), or the people with a tag, the marked people or the ones of a saved search (the same
 * choices as the export of a part of the file), on a page of its own, as an SVG image or as a PDF. The format is the one of the
 * extension of the file. What is on the screen does not matter: the chart is built from the file.
 * <p>
 * The SVG and the PDF are vector, with the names as text. A PDF can be a single page as large as the chart, or tiles of a standard paper
 * (see {@link TemporalPdfWriter.Paper}).
 * </p>
 */
public final class SaveTreeDialog{

	private static final Logger LOGGER = LoggerFactory.getLogger(SaveTreeDialog.class);

	private static final String KEY_ANCESTORS = "saveTree.ancestors";
	private static final String KEY_DESCENDANTS = "saveTree.descendants";
	private static final String KEY_COLLATERALS = "saveTree.collaterals";
	private static final String KEY_PARTNERS = "saveTree.partners";
	private static final String KEY_IN_LAWS = "saveTree.inLaws";
	private static final String KEY_PAPER = "saveTree.paper";
	private static final String KEY_LANDSCAPE = "saveTree.landscape";
	private static final String KEY_COMPACT = "saveTree.compact";
	private static final String KEY_IDS = "saveTree.ids";
	private static final String KEY_NUMBERS = "saveTree.numbers";


	private SaveTreeDialog(){}


	/** Which people the chart is made of. */
	private enum Scope{ AROUND, TAGGED, MARKED, GROUP }


	/**
	 * @param owner	The window the dialogs belong to.
	 * @param repository	The relationships of the file.
	 * @param model	The file (its tags, its marked people).
	 * @param documentPath	The path of the file, where its saved searches are kept (can be {@code null}).
	 * @param rootId	The person the tree can be drawn around (can be {@code null}).
	 * @return	Whether there was something to choose (at least a person, a tag, a mark or a saved search).
	 */
	public static boolean show(final Component owner, final GenealogyRepository repository, final FLEFModel model, final String documentPath,
			final String rootId){
		final AppPreferences preferences = AppPreferences.getInstance();

		//what cannot be chosen is not offered: no person in focus, no tag, nobody marked, no saved search
		final String rootName = (rootId != null && model.hasRecord(rootId) && model.getRecordById(rootId) != null
			? StringUtils.defaultIfBlank(IndividualReader.extractPrimaryFullname(model.getRecordById(rootId)), "?"): null);
		final Set<String> tagNames = new TreeSet<>();
		model.tags()
			.snapshot()
			.values()
			.forEach(tagNames::addAll);
		final SavedSearchStore searches = SavedSearchStore.forDocument(documentPath);
		final List<Scope> scopes = new ArrayList<>();
		final List<String> scopeLabels = new ArrayList<>();
		if(rootName != null){
			scopes.add(Scope.AROUND);
			scopeLabels.add(I18N.tf("dialog.save_tree.scope.around", rootName));
		}
		if(!tagNames.isEmpty()){
			scopes.add(Scope.TAGGED);
			scopeLabels.add(I18N.t("dialog.save_tree.scope.tagged"));
		}
		if(!model.marks().isEmpty()){
			scopes.add(Scope.MARKED);
			scopeLabels.add(I18N.tf("dialog.save_tree.scope.marked", model.marks().size()));
		}
		if(!searches.list().isEmpty()){
			scopes.add(Scope.GROUP);
			scopeLabels.add(I18N.t("dialog.save_tree.scope.group"));
		}
		if(scopes.isEmpty())
			return false;

		final JComboBox<String> scope = new JComboBox<>(scopeLabels.toArray(new String[0]));
		final JComboBox<String> detail = new JComboBox<>();

		final JCheckBox numbers = new JCheckBox(I18N.t("dialog.save_tree.numbers"),
			Boolean.parseBoolean(preferences.stringValue(KEY_NUMBERS, "false")));
		final int storedAncestors = preferences.intValue(KEY_ANCESTORS, 4);
		final int storedDescendants = preferences.intValue(KEY_DESCENDANTS, 2);
		final JSpinner ancestors = new JSpinner(new SpinnerNumberModel(storedAncestors < ChartOptions.ALL_GENERATIONS? storedAncestors: 4, 0,
			ChartOptions.ALL_GENERATIONS - 1, 1));
		final JSpinner descendants = new JSpinner(new SpinnerNumberModel(storedDescendants < ChartOptions.ALL_GENERATIONS? storedDescendants: 2, 0,
			ChartOptions.ALL_GENERATIONS - 1, 1));
		final JCheckBox allAncestors = new JCheckBox(I18N.t("dialog.save_tree.all_generations"), storedAncestors >= ChartOptions.ALL_GENERATIONS);
		final JCheckBox allDescendants = new JCheckBox(I18N.t("dialog.save_tree.all_generations"), storedDescendants >= ChartOptions.ALL_GENERATIONS);
		final JComboBox<String> collaterals = new JComboBox<>(new String[]{I18N.t("dialog.save_tree.collaterals.none"),
			I18N.t("dialog.save_tree.collaterals.siblings"), I18N.t("dialog.save_tree.collaterals.cousins")});
		collaterals.setSelectedIndex(Math.clamp(preferences.intValue(KEY_COLLATERALS, 0), 0, 2));
		final JCheckBox partners = new JCheckBox(I18N.t("dialog.save_tree.partners"),
			Boolean.parseBoolean(preferences.stringValue(KEY_PARTNERS, "true")));
		final JCheckBox inLaws = new JCheckBox(I18N.t("dialog.save_tree.in_laws"),
			Boolean.parseBoolean(preferences.stringValue(KEY_IN_LAWS, "false")));
		partners.addActionListener(e -> inLaws.setEnabled(partners.isSelected()));
		inLaws.setEnabled(partners.isSelected());
		//the generations, the collaterals and the numbers are of a chart around a person; a tag, a mark or a search say who is in it
		final Runnable updateScope = () -> {
			final Scope chosen = scopes.get(scope.getSelectedIndex());
			final boolean around = (chosen == Scope.AROUND);
			ancestors.setEnabled(around && !allAncestors.isSelected());
			descendants.setEnabled(around && !allDescendants.isSelected());
			allAncestors.setEnabled(around);
			allDescendants.setEnabled(around);
			collaterals.setEnabled(around);
			numbers.setEnabled(around);
			detail.removeAllItems();
			if(chosen == Scope.TAGGED)
				tagNames.forEach(detail::addItem);
			else if(chosen == Scope.GROUP)
				searches.list()
					.forEach(search -> detail.addItem(search.name()));
			detail.setVisible(chosen == Scope.TAGGED || chosen == Scope.GROUP);
		};
		scope.addActionListener(e -> updateScope.run());
		allAncestors.addActionListener(e -> updateScope.run());
		allDescendants.addActionListener(e -> updateScope.run());
		final TemporalPdfWriter.Paper[] papers = TemporalPdfWriter.Paper.values();
		final String[] paperNames = {I18N.t("dialog.save_tree.paper.single"), "A4", "A3", "A2", "Letter"};
		final JComboBox<String> paper = new JComboBox<>(paperNames);
		paper.setSelectedIndex(Math.clamp(preferences.intValue(KEY_PAPER, 0), 0, papers.length - 1));
		final JCheckBox landscape = new JCheckBox(I18N.t("dialog.save_tree.landscape"),
			Boolean.parseBoolean(preferences.stringValue(KEY_LANDSCAPE, "true")));
		paper.addActionListener(e -> landscape.setEnabled(paper.getSelectedIndex() > 0));
		landscape.setEnabled(paper.getSelectedIndex() > 0);

		final JComboBox<String> content = new JComboBox<>(new String[]{I18N.t("dialog.save_tree.content.standard"),
			I18N.t("dialog.save_tree.content.compact")});
		content.setSelectedIndex(Boolean.parseBoolean(preferences.stringValue(KEY_COMPACT, "false"))? 1: 0);
		final JCheckBox ids = new JCheckBox(I18N.t("dialog.save_tree.ids"), Boolean.parseBoolean(preferences.stringValue(KEY_IDS, "false")));

		//the font of the PDF: the one chosen for the reports is remembered, and is the one offered here
		final ReportPreferences reportPreferences = ReportPreferences.application();
		final String automatic = I18N.t("text.report.font_automatic");
		final List<String> families = new ArrayList<>();
		families.add(automatic);
		families.addAll(Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment()
			.getAvailableFontFamilyNames()));
		final JComboBox<String> font = new JComboBox<>(families.toArray(new String[0]));
		font.setMaximumRowCount(16);
		font.setToolTipText(I18N.t("dialog.save_tree.font.tooltip"));
		final String remembered = reportPreferences.font();
		font.setSelectedItem(remembered != null && families.contains(remembered)? remembered: automatic);
		//each family in its own letters
		font.setRenderer(new DefaultListCellRenderer(){
			@Override
			public Component getListCellRendererComponent(final JList<?> list, final Object value, final int index,
					final boolean selected, final boolean focus){
				final JLabel label = (JLabel)super.getListCellRendererComponent(list, value, index, selected, focus);
				if(value instanceof String name && !automatic.equals(name))
					label.setFont(new Font(name, Font.PLAIN, label.getFont().getSize()));
				return label;
			}
		});
		//only the families that have every letter of the chart (the automatic one takes the missing ones from the others)
		final Supplier<ChartOptions> current = () -> {
			final Scope chosen = scopes.get(scope.getSelectedIndex());
			final boolean withInLaws = partners.isSelected() && inLaws.isSelected();
			final int ancestorsNow = (allAncestors.isSelected()? ChartOptions.ALL_GENERATIONS: (Integer)ancestors.getValue());
			final int descendantsNow = (allDescendants.isSelected()? ChartOptions.ALL_GENERATIONS: (Integer)descendants.getValue());
			if(chosen == Scope.AROUND)
				return new ChartOptions(rootId, ancestorsNow, descendantsNow, ChartOptions.Collaterals.values()[collaterals.getSelectedIndex()],
					partners.isSelected(), withInLaws, content.getSelectedIndex() == 1, ids.isSelected(), numbers.isSelected());
			return ChartOptions.of(people(model, chosen, (String)detail.getSelectedItem(), searches), partners.isSelected(), withInLaws,
				content.getSelectedIndex() == 1, ids.isSelected());
		};
		final String[] lastLetters = {null};
		final Runnable filterFonts = () -> {
			final FamilyChart chart = FamilyChartBuilder.build(repository, current.get());
			final Set<Integer> letters = new HashSet<>();
			for(final FamilyChart.Person person : chart.persons())
				(person.name() + person.info()).codePoints()
					.filter(cp -> !Character.isWhitespace(cp))
					.forEach(letters::add);
			final String key = letters.stream().sorted().map(String::valueOf).collect(Collectors.joining(","));
			if(key.equals(lastLetters[0]))
				return;

			lastLetters[0] = key;
			final Object selected = font.getSelectedItem();
			final List<String> usable = new ArrayList<>();
			usable.add(automatic);
			for(final String family : families.subList(1, families.size())){
				final Font candidate = new Font(family, java.awt.Font.PLAIN, 12);
				if(letters.stream().allMatch(candidate::canDisplay))
					usable.add(family);
			}
			font.setModel(new DefaultComboBoxModel<>(usable.toArray(new String[0])));
			font.setSelectedItem(usable.contains(selected)? selected: automatic);
		};
		font.addPopupMenuListener(new PopupMenuListener(){
			@Override
			public void popupMenuWillBecomeVisible(final PopupMenuEvent e){
				filterFonts.run();
			}

			@Override
			public void popupMenuWillBecomeInvisible(final PopupMenuEvent e){}

			@Override
			public void popupMenuCanceled(final PopupMenuEvent e){}
		});
		filterFonts.run();

		final JPanel form = new JPanel(new GridBagLayout());
		form.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
		//with one choice only there is nothing to choose: the row is not shown if it is the family around the person (the usual case)
		if(scopes.size() > 1 || scopes.getFirst() != Scope.AROUND){
			final JPanel who = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
			who.add(scopes.size() > 1? scope: new JLabel(scopeLabels.getFirst()));
			detail.setBorder(ComponentOrientations.emptyBorder(0, 6, 0, 0));
			who.add(detail);
			row(form, 0, I18N.t("dialog.save_tree.scope"), who);
		}
		row(form, 1, I18N.t("dialog.save_tree.ancestors"), withAll(ancestors, allAncestors));
		row(form, 2, I18N.t("dialog.save_tree.descendants"), withAll(descendants, allDescendants));
		row(form, 3, I18N.t("dialog.save_tree.collaterals"), collaterals);
		row(form, 4, null, partners);
		row(form, 5, null, inLaws);
		row(form, 6, I18N.t("dialog.save_tree.paper"), paper);
		row(form, 7, null, landscape);
		row(form, 8, I18N.t("dialog.save_tree.content"), content);
		row(form, 9, null, ids);
		row(form, 10, null, numbers);
		row(form, 11, I18N.t("dialog.save_tree.font"), font);
		updateScope.run();
		if(PluginLoader.fontsDirectory() != null && !ComponentsDialog.hasFonts()){
			final JPanel pack = new JPanel(new BorderLayout(8, 0));
			final JLabel note = new JLabel("<html><body style='width:260px'>" + I18N.t("text.report.font_pack_missing") + "</body></html>");
			final JButton download = new JButton(I18N.t("button.report.download_fonts"));
			download.setToolTipText(I18N.t("tooltip.report.download_fonts"));
			download.addActionListener(e -> {
				ComponentsDialog.show(SwingUtilities.getWindowAncestor(form));
				pack.setVisible(!ComponentsDialog.hasFonts());
				SwingUtilities.getWindowAncestor(form).pack();
			});
			pack.add(note, BorderLayout.CENTER);
			pack.add(download, BorderLayout.LINE_END);
			final GridBagConstraints packConstraints = new GridBagConstraints();
			packConstraints.gridx = 0;
			packConstraints.gridy = 13;
			packConstraints.gridwidth = 2;
			packConstraints.fill = GridBagConstraints.HORIZONTAL;
			packConstraints.insets = new Insets(8, 2, 0, 2);
			form.add(pack, packConstraints);
		}

		if(JOptionPane.showConfirmDialog(owner, form, I18N.t("dialog.save_tree.title"), JOptionPane.OK_CANCEL_OPTION,
				JOptionPane.QUESTION_MESSAGE) != JOptionPane.OK_OPTION)
			return true;

		final int ancestorsValue = (allAncestors.isSelected()? ChartOptions.ALL_GENERATIONS: (Integer)ancestors.getValue());
		final int descendantsValue = (allDescendants.isSelected()? ChartOptions.ALL_GENERATIONS: (Integer)descendants.getValue());
		preferences.setStringValue(KEY_ANCESTORS, String.valueOf(ancestorsValue));
		preferences.setStringValue(KEY_DESCENDANTS, String.valueOf(descendantsValue));
		preferences.setStringValue(KEY_COLLATERALS, String.valueOf(collaterals.getSelectedIndex()));
		preferences.setStringValue(KEY_PARTNERS, String.valueOf(partners.isSelected()));
		preferences.setStringValue(KEY_IN_LAWS, String.valueOf(inLaws.isSelected()));
		preferences.setStringValue(KEY_PAPER, String.valueOf(paper.getSelectedIndex()));
		preferences.setStringValue(KEY_LANDSCAPE, String.valueOf(landscape.isSelected()));
		preferences.setStringValue(KEY_COMPACT, String.valueOf(content.getSelectedIndex() == 1));
		preferences.setStringValue(KEY_IDS, String.valueOf(ids.isSelected()));
		preferences.setStringValue(KEY_NUMBERS, String.valueOf(numbers.isSelected()));

		final String chosenFont = (font.getSelectedItem() == null || automatic.equals(font.getSelectedItem())? null: (String)font.getSelectedItem());
		reportPreferences.setFont(chosenFont);

		final ChartOptions options = current.get();
		save(owner, repository, options, papers[paper.getSelectedIndex()], landscape.isSelected(), chosenFont);
		return true;
	}

	/** The same people as the export of a part of the file: the ones with the tag, the marked ones, the ones that hold a saved search. */
	private static Set<String> people(final FLEFModel model, final Scope scope, final String name, final SavedSearchStore searches){
		return switch(scope){
			case TAGGED -> ExportPreparer.taggedIndividuals(model, model, name);
			case MARKED -> ExportPreparer.markedIndividuals(model, model);
			case GROUP -> {
				final SavedSearchStore.SavedSearch search = (name != null? searches.get(name): null);
				yield ExportPreparer.groupIndividuals(model, model, (search != null? search.query(): null));
			}
			case AROUND -> Set.of();
		};
	}

	private static JPanel withAll(final JSpinner spinner, final JCheckBox all){
		final JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
		panel.add(spinner);
		all.setBorder(ComponentOrientations.emptyBorder(0, 8, 0, 0));
		panel.add(all);
		return panel;
	}

	private static void row(final JPanel form, final int y, final String label, final Component field){
		final GridBagConstraints c = new GridBagConstraints();
		c.gridy = y;
		c.insets = new Insets(2, 2, 2, 8);
		c.anchor = GridBagConstraints.LINE_START;
		if(label != null){
			c.gridx = 0;
			form.add(new JLabel(label), c);
			c.gridx = 1;
			form.add(field, c);
		}
		else{
			c.gridx = 0;
			c.gridwidth = 2;
			form.add(field, c);
		}
	}

	private static void save(final Component owner, final GenealogyRepository repository, final ChartOptions options,
			final TemporalPdfWriter.Paper paper, final boolean landscape, final String font){
		final String title = I18N.t("dialog.save_tree.title");
		final JFileChooser chooser = new JFileChooser();
		chooser.setDialogTitle(title);
		chooser.setAcceptAllFileFilterUsed(false);
		final FileNameExtensionFilter pdfFilter = new FileNameExtensionFilter(I18N.t("text.file_filter.pdf"), "pdf");
		final FileNameExtensionFilter svgFilter = new FileNameExtensionFilter(I18N.t("file.filter.svg"), "svg");
		chooser.addChoosableFileFilter(pdfFilter);
		chooser.addChoosableFileFilter(svgFilter);
		chooser.setFileFilter(pdfFilter);
		chooser.setSelectedFile(new File("tree.pdf"));
		//the extension of the name follows the type chosen
		chooser.addPropertyChangeListener(JFileChooser.FILE_FILTER_CHANGED_PROPERTY, e -> {
			final String extension = (chooser.getFileFilter() == svgFilter? ".svg": ".pdf");
			final File selected = chooser.getSelectedFile();
			String base = (selected != null? selected.getName(): "tree");
			final int dot = base.lastIndexOf('.');
			if(dot > 0 && (base.regionMatches(true, dot, ".pdf", 0, 4) || base.regionMatches(true, dot, ".svg", 0, 4)))
				base = base.substring(0, dot);
			chooser.setSelectedFile(new File(selected != null && selected.getParentFile() != null? selected.getParentFile(): chooser.getCurrentDirectory(), base + extension));
		});
		if(chooser.showSaveDialog(owner) != JFileChooser.APPROVE_OPTION)
			return;

		//the extension typed decides; without one, the filter chosen
		File target = chooser.getSelectedFile();
		final String name = target.getName().toLowerCase(Locale.ROOT);
		final boolean svg;
		if(name.endsWith(".svg"))
			svg = true;
		else if(name.endsWith(".pdf"))
			svg = false;
		else{
			svg = (chooser.getFileFilter() == svgFilter);
			target = new File(target.getParentFile(), target.getName() + (svg? ".svg": ".pdf"));
		}
		if(target.exists() && MessageDialogs.confirm(owner, I18N.t("confirmation.overwrite.export.message"),
				I18N.t("confirmation.overwrite.export.title"), JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE)
				!= JOptionPane.YES_OPTION)
			return;

		final Window window = (owner instanceof Window w? w: SwingUtilities.getWindowAncestor(owner));
		final ProgressDialog progress = new ProgressDialog(window, title, I18N.tf("dialog.save_tree.progress", target.getName()));
		final File file = target;
		final boolean asSvg = svg;
		final SwingWorker<Boolean, Void> worker = new SwingWorker<>(){
			@Override
			protected Boolean doInBackground() throws Exception{
				progress.update(5, I18N.t("dialog.save_tree.progress.people"));
				progress.checkCancelled();
				final FamilyChart chart = FamilyChartBuilder.build(repository, options);
				if(chart.persons().isEmpty())
					return false;

				progress.checkCancelled();
				progress.update(30, I18N.t("dialog.save_tree.progress.drawing"));
				final TemporalDrawing.Drawing drawing = FamilyChartDrawing.of(chart);
				progress.checkCancelled();
				progress.update(40, I18N.t("dialog.save_tree.progress.writing"));
				//written aside and moved over the target at the end: a failure or a cancel leaves the target as it was
				final Path targetPath = file.toPath().toAbsolutePath();
				final Path temporary = Files.createTempFile(targetPath.getParent(), targetPath.getFileName() + ".", ".tmp");
				try{
					try(final OutputStream out = Files.newOutputStream(temporary)){
						if(asSvg){
							final Writer writer = new OutputStreamWriter(out, StandardCharsets.UTF_8);
							writer.write(TemporalSvgWriter.write(drawing));
							writer.flush();
						}
						else
							TemporalPdfWriter.write(drawing, paper, landscape, out, percent -> {
								progress.checkCancelled();
								progress.update(40 + percent * 60 / 100, I18N.t("dialog.save_tree.progress.writing"));
							}, font);
					}
					progress.checkCancelled();
					try{
						Files.move(temporary, targetPath, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
					}
					catch(final AtomicMoveNotSupportedException ignored){
						Files.move(temporary, targetPath, StandardCopyOption.REPLACE_EXISTING);
					}
				}
				catch(final IOException | RuntimeException e){
					Files.deleteIfExists(temporary);
					throw e;
				}
				return true;
			}

			@Override
			protected void done(){
				progress.close();
				try{
					if(get())
						SavedFileNotice.show(owner, title, I18N.tf("text.tree_image.saved", file.getAbsolutePath()), file);
					else
						MessageDialogs.show(owner, I18N.t("dialog.save_tree.empty"), title, JOptionPane.INFORMATION_MESSAGE);
				}
				catch(final InterruptedException ie){
					Thread.currentThread()
						.interrupt();
				}
				catch(final CancellationException ce){
					//abandoned by the user (ESC): nothing was written, nothing to tell
				}
				catch(final ExecutionException ee){
					final Throwable cause = (ee.getCause() != null? ee.getCause(): ee);
					//abandoned by the user (ESC): nothing was written, nothing to tell
					if(cause instanceof CancellationException)
						return;
					LOGGER.error("Unable to save the tree to {}", file, cause);
					MessageDialogs.show(owner, I18N.tf("error.file.write", file.getAbsolutePath(), (cause.getMessage() != null? cause.getMessage(): cause.toString())),
						I18N.t("error.title"), JOptionPane.ERROR_MESSAGE);
				}
			}
		};
		progress.onCancel(() -> worker.cancel(true));
		worker.execute();
		//modal: it blocks the caller until done() closes the dialog
		progress.setVisible(true);
	}

}
