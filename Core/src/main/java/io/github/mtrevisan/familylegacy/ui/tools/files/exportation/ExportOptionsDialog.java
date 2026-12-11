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

import io.github.mtrevisan.familylegacy.exporter.ExportOptions;
import io.github.mtrevisan.familylegacy.exporter.ExportScope;
import io.github.mtrevisan.familylegacy.exporter.FileExporter;
import io.github.mtrevisan.familylegacy.exporter.SourceLevel;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.privacy.PrivacyPolicy;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;
import io.github.mtrevisan.familylegacy.search.query.SavedSearchStore;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import org.apache.commons.lang3.StringUtils;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Window;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;


/**
 * The wizard that asks what to export: the records (all, the ones with a tag, a person and the relatives), the privacy of the living
 * people, the media and the level of detail of the sources. It also says that the format is best-effort and lossy, unlike FLEF.
 */
final class ExportOptionsDialog extends JDialog{

	private final JRadioButton whole = new JRadioButton(I18N.t("export.wizard.scope.whole"), true);
	private final JRadioButton tagged = new JRadioButton(I18N.t("export.wizard.scope.tagged"));
	private final JRadioButton person = new JRadioButton();
	private final JRadioButton marked = new JRadioButton();
	private final JRadioButton grouped = new JRadioButton(I18N.t("export.wizard.scope.group"));
	private final JComboBox<String> groups = new JComboBox<>();
	private final JComboBox<String> tags = new JComboBox<>();
	private final JComboBox<String> privacy = new JComboBox<>();
	private final JCheckBox media = new JCheckBox(I18N.t("export.wizard.media"), true);
	private final JComboBox<String> sources = new JComboBox<>();
	private final String focusId;
	private final SavedSearchStore searches;
	private final Path projectDirectory;

	private ExportOptions result;


	private ExportOptionsDialog(final Window owner, final FileExporter exporter, final FLEFModel model, final String focusId,
			final String documentPath){
		super(owner, exporter.dialogTitle(), ModalityType.APPLICATION_MODAL);

		GUIHelper.installEscapeToClose(this);

		this.focusId = focusId;
		searches = SavedSearchStore.forDocument(documentPath);
		Path directory = null;
		if(StringUtils.isNotBlank(documentPath))
			try{
				final Path parent = Path.of(documentPath).toAbsolutePath().getParent();
				directory = parent;
			}
			catch(final InvalidPathException ignored){
				//no usable path: relative media are resolved against the working directory
			}
		projectDirectory = directory;

		for(final SavedSearchStore.SavedSearch search : searches.list())
			groups.addItem(search.name());
		grouped.setToolTipText(I18N.t("export.wizard.scope.group.tooltip"));

		final Set<String> tagNames = new TreeSet<>();
		model.tags()
			.snapshot()
			.values()
			.forEach(tagNames::addAll);
		tagNames.forEach(tags::addItem);
		for(final JRadioButton radio : List.of(whole, tagged, person, grouped, marked))
			radio.addActionListener(e -> updateScope());

		final FLEFRecord focus = (focusId != null && model.hasRecord(focusId)? model.getRecordById(focusId): null);
		final String focusName = (focus != null? StringUtils.defaultString(IndividualReader.extractPrimaryFullname(focus)): null);
		person.setText(I18N.tf("export.wizard.scope.person", StringUtils.defaultIfBlank(focusName, "?")));

		final ButtonGroup group = new ButtonGroup();
		group.add(whole);
		group.add(tagged);
		group.add(person);
		group.add(grouped);
		group.add(marked);

		for(final PrivacyPolicy policy : PrivacyPolicy.values())
			privacy.addItem(I18N.t("menu.view.privacy." + policy.name().toLowerCase(Locale.ROOT)));
		privacy.setSelectedIndex(PrivacyService.policy().ordinal());
		sources.addItem(I18N.t("export.wizard.sources.none"));
		sources.addItem(I18N.t("export.wizard.sources.citations"));
		sources.addItem(I18N.t("export.wizard.sources.full"));
		sources.setSelectedIndex(SourceLevel.FULL.ordinal());

		final JPanel scope = new JPanel();
		scope.setLayout(new BoxLayout(scope, BoxLayout.Y_AXIS));
		scope.setBorder(BorderFactory.createTitledBorder(I18N.t("export.wizard.scope")));
		scope.add(left(whole));
		final JPanel taggedRow = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 0));
		taggedRow.add(tagged);
		taggedRow.add(tags);
		scope.add(left(taggedRow));
		final JPanel groupRow = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 0));
		groupRow.add(grouped);
		groupRow.add(groups);
		scope.add(left(groupRow));
		scope.add(left(person));
		scope.add(left(marked));

		//what cannot be chosen is not shown (no tag, no saved search, no person in focus), and a list only when its option is chosen
		taggedRow.setVisible(!tagNames.isEmpty());
		groupRow.setVisible(groups.getItemCount() > 0);
		person.setVisible(focus != null);
		marked.setText(I18N.tf("export.wizard.scope.marked", model.marks().size()));
		marked.setVisible(!model.marks().isEmpty());
		updateScope();

		final JPanel details = new JPanel();
		details.setLayout(new BoxLayout(details, BoxLayout.Y_AXIS));
		details.setBorder(BorderFactory.createTitledBorder(I18N.t("export.wizard.details")));
		details.add(row(I18N.l("export.wizard.privacy"), privacy));
		details.add(left(media));
		details.add(row(I18N.l("export.wizard.sources"), sources));

		final JLabel note = new JLabel("<html><body style='width: 420px'>" + I18N.t("export.wizard.lossy") + "</body></html>");
		note.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));

		final JPanel center = new JPanel();
		center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
		center.setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));
		center.add(scope);
		center.add(Box.createVerticalStrut(6));
		center.add(details);
		center.add(note);

		final JButton ok = new JButton(I18N.t("button.ok"));
		ok.addActionListener(e -> accept());
		final JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING));
		buttons.add(ok);

		setLayout(new BorderLayout());
		add(center, BorderLayout.CENTER);
		add(buttons, BorderLayout.SOUTH);
		getRootPane().setDefaultButton(ok);
		pack();
		setResizable(false);
		setLocationRelativeTo(owner);
	}


	/** @return	The options chosen, {@code null} if the user cancelled. */
	static ExportOptions ask(final Component owner, final FileExporter exporter, final FLEFModel model, final String focusId,
			final String documentPath){
		final Window window = (owner instanceof Window w? w: SwingUtilities.getWindowAncestor(owner));
		final ExportOptionsDialog dialog = new ExportOptionsDialog(window, exporter, model, focusId, documentPath);
		dialog.setVisible(true);
		return dialog.result;
	}

	private void accept(){
		final ExportScope scope = (tagged.isSelected()? ExportScope.TAGGED
			: (grouped.isSelected()? ExportScope.GROUP
			: (marked.isSelected()? ExportScope.MARKED
			: (person.isSelected()? ExportScope.PERSON_AND_RELATIVES: ExportScope.WHOLE_TREE))));
		final String tag = (scope == ExportScope.TAGGED? (String)tags.getSelectedItem(): null);
		final SavedSearchStore.SavedSearch search = (scope == ExportScope.GROUP? searches.get((String)groups.getSelectedItem()): null);
		result = new ExportOptions(scope, (scope == ExportScope.PERSON_AND_RELATIVES? focusId: null), tag,
			(search != null? search.query(): null), PrivacyPolicy.values()[privacy.getSelectedIndex()], media.isSelected(), SourceLevel.values()[sources.getSelectedIndex()],
			projectDirectory);
		dispose();
	}

	private void updateScope(){
		tags.setVisible(tagged.isSelected());
		groups.setVisible(grouped.isSelected());
		if(isShowing())
			pack();
	}

	private static JComponent left(final JComponent component){
		component.setAlignmentX(Component.LEFT_ALIGNMENT);
		return component;
	}

	private static JComponent row(final String label, final JComponent component){
		final JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 2));
		panel.add(GUIHelper.labelFor(label, component));
		panel.add(component);
		return left(panel);
	}

}
