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
package io.github.mtrevisan.familylegacy.ui.components.quickentry;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.quickentry.HouseholdRelation;
import io.github.mtrevisan.familylegacy.quickentry.LocatorStepper;
import io.github.mtrevisan.familylegacy.quickentry.RecordEntry;
import io.github.mtrevisan.familylegacy.quickentry.RecordRef;
import io.github.mtrevisan.familylegacy.quickentry.RecordTemplate;
import io.github.mtrevisan.familylegacy.quickentry.RecordTemplates;
import io.github.mtrevisan.familylegacy.quickentry.RepositoryLookup;
import io.github.mtrevisan.familylegacy.quickentry.SeriesMemory;
import io.github.mtrevisan.familylegacy.quickentry.SourceLookup;
import io.github.mtrevisan.familylegacy.ui.components.searches.service.RecordSelectionDialog;
import io.github.mtrevisan.familylegacy.ui.handlers.MediaHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.RecordTypeHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.RepositoryHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.SourceHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.DialogChangeGuard;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.HintTextField;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import io.github.mtrevisan.familylegacy.ui.helpers.PickMenu;
import net.miginfocom.swing.MigLayout;
import org.apache.commons.lang3.StringUtils;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.UIManager;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.Window;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;


/**
 * The form of one record of a register (a birth, a marriage, a burial...), as the document prints it: the date and the place, the people
 * it names with their roles, the transcript and the scan. One <b>OK</b> writes everything (see {@link RecordEntry}); the dialog only asks,
 * and hands what the user typed to the {@link Committer}.
 * <p>
 * <b>Series.</b> A register is copied page after page: with <em>Keep the form open</em> the form stays after the record is entered, with the
 * same source, the locator one step on (see {@link LocatorStepper}), the same place and the same scan, and the people empty; a person
 * who was entered already is remembered ({@link SeriesMemory}): the same name is the same person, without asking again, until the user
 * says <em>Forget the people met</em>. The date stays for a household (all the households of a census are of the same day).
 */
public final class RecordEntryDialog extends JDialog{

	private static final int LOOKUP_LIMIT = 10;
	private static final double MAX_HEIGHT_SHARE = 0.8;
	private static final int HINT_WIDTH = 560;

	/** The kind of record and the choice of the series, kept for the next time the form is opened (in this run). */
	private static String lastKindId;
	private static boolean lastSeries;


	/** Writes what the user typed. */
	@FunctionalInterface
	public interface Committer{

		/**
		 * @param input	What the user filled in.
		 * @return	What was written, {@code null} if there was nothing to write.
		 * @throws IllegalArgumentException	If the record cannot be written (the user is told, and the form stays open).
		 */
		Entered commit(RecordEntry.Input input);

	}

	/**
	 * What a commit did.
	 *
	 * @param sourceId	The id of the source that the record is cited from ({@code null} if it is not cited).
	 * @param summary	What was written, in words.
	 * @param people	The individuals of the people that were written (see {@link RecordEntry.Created#people()}), to remember them.
	 */
	public record Entered(String sourceId, String summary, List<RecordEntry.People> people){

		public Entered{
			people = (people != null? List.copyOf(people): List.of());
		}

		public Entered(final String sourceId, final String summary){
			this(sourceId, summary, null);
		}

	}


	private final FLEFModel model;
	private final Committer committer;

	private final JComboBox<RecordTemplate> kindCombo;
	private final HintTextField sourceField = new HintTextField(30);
	private final JTextField locatorField = new JTextField(30);
	private final HintTextField repositoryField = new HintTextField(30);
	private final LifeFactRow eventRow;
	private final JPanel eventGrid = new JPanel(new MigLayout("ins 0,hidemode 3,fillx,gapy 5", "[right]rel[]rel[right]rel[grow,fill]rel[]"));
	private final JPanel peoplePanel = new JPanel(new MigLayout("ins 0,hidemode 3,fillx,gapy 6", "[grow,fill]"));
	private final JTextArea transcriptArea = new JTextArea(4, 40);
	private final HintTextField mediaField = new HintTextField(30);
	private final JTextField pageField = new JTextField(5);
	private final JCheckBox seriesCheck = new JCheckBox(I18N.t("dialog.record_entry.series"));
	private final JLabel statusLabel = new JLabel(StringUtils.SPACE);
	private final JButton forgetButton = new JButton(I18N.t("dialog.record_entry.forget"));
	private final SeriesMemory memory = new SeriesMemory();

	/** The rows of the people, by the slot of the record (in the order of the slots). */
	private final Map<RecordTemplate.Slot, List<RecordPersonRow>> rows = new LinkedHashMap<>();
	private final Map<RecordTemplate.Slot, JPanel> rowPanels = new LinkedHashMap<>();

	/** The records chosen with the right button of the mouse, and the text they put in the field (the choice holds while the text is the same). */
	private String pickedSourceId;
	private final PickerCreations creations;
	/** The records of the file that the entered records use (a record that a picker made and that is not one of these is taken away at the end). */
	private final Set<String> usedIds = new HashSet<>();
	private String pickedSourceText;
	private String pickedRepositoryId;
	private String pickedRepositoryText;
	private String pickedMediaId;
	private String pickedMediaText;

	private LifeFactRow.Asker asker = (parent, message, title, options) -> {
		//(two candidates can be written the same: they are numbered, or the second could never be chosen)
		final List<String> shown = new ArrayList<>(options.size());
		final Map<String, Integer> seen = new HashMap<>();
		for(final String option : options){
			final int times = seen.merge(option, 1, Integer::sum);
			shown.add(java.util.Collections.frequency(options, option) > 1? option + " (" + times + ")": option);
		}
		final Object choice = MessageDialogs.choose(parent, message, title, shown.toArray(), shown.getFirst());
		return (choice instanceof String picked? shown.indexOf(picked): -1);
	};
	private LifeFactRow.Reporter reporter = (parent, message) -> MessageDialogs.show(parent, message, I18N.t("validation.title"),
		JOptionPane.ERROR_MESSAGE);


	/**
	 * Asks the user for a record of a register.
	 *
	 * @param owner	The window that owns the dialog.
	 * @param model	The model.
	 * @param committer	Writes each record that the user confirms.
	 */
	public static void show(final Window owner, final FLEFModel model, final Committer committer){
		new RecordEntryDialog(owner, model, committer, RecordTemplates.all())
			.setVisible(true);
	}


	RecordEntryDialog(final Window owner, final FLEFModel model, final Committer committer, final List<RecordTemplate> templates){
		super(owner, I18N.t("dialog.record_entry.title"), ModalityType.APPLICATION_MODAL);

		this.model = model;
		this.creations = new PickerCreations(model);
		this.committer = committer;
		eventRow = new LifeFactRow(this, model, "dialog.record_entry.date");

		kindCombo = new JComboBox<>(templates.toArray(RecordTemplate[]::new));
		kindCombo.setRenderer(new DefaultListCellRenderer(){
			@Override
			public Component getListCellRendererComponent(final JList<?> list, final Object value, final int index, final boolean isSelected,
					final boolean cellHasFocus){
				return super.getListCellRendererComponent(list, nameOf((RecordTemplate)value), index, isSelected, cellHasFocus);
			}
		});
		for(final RecordTemplate template : templates)
			if(template.id().equals(lastKindId))
				kindCombo.setSelectedItem(template);
		kindCombo.setToolTipText(I18N.t("dialog.record_entry.kind.tooltip"));
		kindCombo.addActionListener(e -> {
			rebuildPeople();
			pack();
		});

		sourceField.setToolTipText(I18N.t("dialog.record_entry.source.tooltip"));
		locatorField.setToolTipText(I18N.t("dialog.quick_citation.locator.tooltip"));
		repositoryField.setToolTipText(I18N.t("dialog.quick_citation.repository.tooltip"));
		mediaField.setToolTipText(I18N.t("dialog.record_entry.scan.tooltip"));
		pageField.setToolTipText(I18N.t("dialog.record_entry.page.tooltip"));
		seriesCheck.setToolTipText(I18N.t("dialog.record_entry.series.tooltip"));
		forgetButton.setToolTipText(I18N.t("dialog.record_entry.forget.tooltip"));
		forgetButton.setEnabled(false);
		forgetButton.addActionListener(e -> forgetPeople());
		seriesCheck.setSelected(lastSeries);
		transcriptArea.setLineWrap(true);
		transcriptArea.setWrapStyleWord(true);
		transcriptArea.setToolTipText(I18N.t("dialog.record_entry.transcript.tooltip"));
		statusLabel.setForeground(UIManager.getColor("Label.disabledForeground"));
		//a record of the file is picked with the right button of the mouse, as every reference
		PickMenu.install(sourceField, this::pickSource, null);
		PickMenu.install(repositoryField, this::pickRepository, null);
		PickMenu.install(mediaField, this::pickMedia, null);

		eventRow.addTo(eventGrid);

		//the content follows the width of the window (a field that does not fit is made narrower, not cut)
		final JPanel content = new ViewportWidthPanel(new MigLayout("ins 10,hidemode 3,fillx,gapy 8", "[grow,fill]"));
		//the hint wraps at a width of its own: a line as long as the text would make the form as wide as the screen
		content.add(new JLabel("<html><body style='width: " + HINT_WIDTH + "px'>" + I18N.t("dialog.record_entry.hint")), "wrap");
		content.add(createKindPanel(), "growx,wrap");
		content.add(createSourcePanel(), "growx,wrap");
		content.add(createEventPanel(), "growx,wrap");
		content.add(peoplePanel, "growx,wrap");
		content.add(createTranscriptPanel(), "growx,wrap");

		//a plain scroll pane: the content follows the width of the viewport, as a Scrollable says
		final JScrollPane scroll = new JScrollPane(content);
		scroll.setBorder(null);
		scroll.setHorizontalScrollBarPolicy(javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		scroll.getVerticalScrollBar()
			.setUnitIncrement(20);

		setLayout(new MigLayout("ins 0,fill", "[grow,fill]", "[grow,fill][]"));
		add(scroll, "grow,wrap");
		final JPanel bottom = new JPanel(new MigLayout("ins 5 10 5 10,fillx", "[grow,fill][]"));
		bottom.add(seriesCheck, "split 3");
		bottom.add(forgetButton);
		bottom.add(statusLabel, "growx");
		bottom.add(GUIHelper.createButtonPanel(this, this::onOk, DialogChangeGuard.guard(this, this::dispose)));
		add(bottom, "growx");

		rebuildPeople();
		pack();
		//the form is as tall as it needs, up to the share of the screen: the rest is scrolled
		final int maxHeight = (GraphicsEnvironment.isHeadless()
			? Integer.MAX_VALUE
			: (int)(GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds().height * MAX_HEIGHT_SHARE));
		final Dimension size = getSize();
		if(size.height > maxHeight)
			setSize(size.width + scroll.getVerticalScrollBar().getPreferredSize().width, maxHeight);
		setLocationRelativeTo(owner);
	}


	private static String nameOf(final RecordTemplate template){
		return (template.name() != null? template.name(): I18N.t("record_form." + template.id(), template.id()));
	}

	private static String labelOf(final RecordTemplate.Slot slot){
		return (slot.label() != null? slot.label(): I18N.t("record_form.slot." + slot.key(), slot.key()));
	}

	private JPanel createKindPanel(){
		final JPanel panel = new JPanel(new MigLayout("ins 5,hidemode 3,fillx", "[right]rel[grow,fill]"));
		panel.setBorder(BorderFactory.createTitledBorder(I18N.t("dialog.record_entry.kind")));
		panel.add(GUIHelper.labelFor(I18N.l("dialog.record_entry.kind"), kindCombo));
		panel.add(kindCombo, "growx 0");
		return panel;
	}

	private JPanel createSourcePanel(){
		final JPanel panel = new JPanel(new MigLayout("ins 5,hidemode 3,fillx,gapy 5", "[right]rel[grow,fill]"));
		panel.setBorder(BorderFactory.createTitledBorder(I18N.t("dialog.record_entry.source")));
		panel.add(GUIHelper.labelFor(I18N.l("dialog.record_entry.source"), sourceField));
		panel.add(sourceField, "growx,wrap");
		panel.add(GUIHelper.labelFor(I18N.l("dialog.quick_citation.locator"), locatorField));
		panel.add(locatorField, "growx,wrap");
		panel.add(GUIHelper.labelFor(I18N.l("dialog.quick_citation.repository"), repositoryField));
		panel.add(repositoryField, "growx");
		return panel;
	}

	private JPanel createEventPanel(){
		final JPanel panel = new JPanel(new MigLayout("ins 5,hidemode 3,fillx", "[grow,fill]"));
		panel.setBorder(BorderFactory.createTitledBorder(I18N.t("dialog.record_entry.event")));
		panel.add(eventGrid, "growx");
		return panel;
	}

	private JPanel createTranscriptPanel(){
		final JPanel panel = new JPanel(new MigLayout("ins 5,hidemode 3,fillx,gapy 5", "[right]rel[grow,fill]rel[]rel[]"));
		panel.setBorder(BorderFactory.createTitledBorder(I18N.t("dialog.record_entry.transcript")));
		final JScrollPane scroll = GUIHelper.createScrollPane(transcriptArea);
		panel.add(scroll, "span 4,growx,wrap");
		panel.add(GUIHelper.labelFor(I18N.l("dialog.record_entry.scan"), mediaField));
		panel.add(mediaField, "growx");
		panel.add(GUIHelper.labelFor(I18N.l("dialog.record_entry.page"), pageField));
		panel.add(pageField);
		return panel;
	}


	/** The rows of the people for the kind of record that is chosen: one block for each slot. */
	private void rebuildPeople(){
		peoplePanel.removeAll();
		rows.clear();
		rowPanels.clear();
		final RecordTemplate template = (RecordTemplate)kindCombo.getSelectedItem();
		if(template != null)
			for(final RecordTemplate.Slot slot : template.slots()){
				final JPanel block = new JPanel(new MigLayout("ins 5,hidemode 3,fillx,gapy 5", "[grow,fill]"));
				block.setBorder(BorderFactory.createTitledBorder(labelOf(slot)));
				final JPanel rowsPanel = new JPanel(new MigLayout("ins 0,hidemode 3,fillx,gapy 8", "[grow,fill]"));
				block.add(rowsPanel, "growx,wrap");
				rows.put(slot, new ArrayList<>(slot.rows()));
				rowPanels.put(slot, rowsPanel);
				for(int i = 0; i < slot.rows(); i ++)
					addRow(slot);
				if(slot.repeatable()){
					final JButton add = new JButton(I18N.t("dialog.record_entry.add_person"));
					add.addActionListener(e -> {
						addRow(slot);
						block.revalidate();
						pack();
					});
					block.add(add, "growx 0,alignx leading");
				}
				peoplePanel.add(block, "growx,wrap");
			}
		peoplePanel.revalidate();
		peoplePanel.repaint();
	}

	private void addRow(final RecordTemplate.Slot slot){
		final RecordPersonRow row = new RecordPersonRow(model, slot, memory);
		rows.get(slot)
			.add(row);
		//the first person of a household is its head
		if(slot.relation() && rows.get(slot).size() == 1)
			row.setRelation(HouseholdRelation.HEAD.label());
		rowPanels.get(slot)
			.add(row.component(), "growx,wrap");
	}


	/** @return	The kind of record that is chosen. */
	RecordTemplate template(){
		return (RecordTemplate)kindCombo.getSelectedItem();
	}

	JComboBox<RecordTemplate> kindCombo(){
		return kindCombo;
	}

	LifeFactRow eventRow(){
		return eventRow;
	}

	/** @return	The rows of the people of a slot of the record that is chosen. */
	List<RecordPersonRow> rowsOf(final String slotKey){
		for(final Map.Entry<RecordTemplate.Slot, List<RecordPersonRow>> entry : rows.entrySet())
			if(entry.getKey().key().equals(slotKey))
				return entry.getValue();
		return List.of();
	}

	/** Types the source, the locator and the transcript (what the user would type). */
	void typeSource(final String title, final String locator, final String transcript){
		LifeFactRow.onEventThread(() -> {
			sourceField.setText(title);
			locatorField.setText(locator);
			transcriptArea.setText(transcript);
		});
	}

	String sourceText(){
		return sourceField.getText();
	}

	String locatorText(){
		return locatorField.getText();
	}

	String transcriptText(){
		return transcriptArea.getText();
	}

	void setSeries(final boolean series){
		LifeFactRow.onEventThread(() -> seriesCheck.setSelected(series));
	}

	String statusText(){
		return statusLabel.getText();
	}

	void setAsker(final LifeFactRow.Asker asker){
		this.asker = asker;
	}

	void setReporter(final LifeFactRow.Reporter reporter){
		this.reporter = reporter;
	}


	/**
	 * Confirms the form: the date is read, the places, the source, the repository and the people that the file already has are decided; the
	 * user stays here if something is not right. Then the record is written, and the form closes (or starts the next record of the series).
	 */
	void onOk(){
		final RecordTemplate template = template();
		if(template == null || !eventRow.prepare())
			return;

		final String title = StringUtils.normalizeSpace(sourceField.getText());
		final String locator = StringUtils.normalizeSpace(locatorField.getText());
		final String transcript = StringUtils.strip(transcriptArea.getText());
		final String mediaText = StringUtils.normalizeSpace(mediaField.getText());
		if(title.isEmpty() && (!locator.isEmpty() || StringUtils.isNotEmpty(transcript) || !mediaText.isEmpty())){
			reporter.report(sourceField, I18N.t("dialog.record_entry.source_required"));
			sourceField.requestFocusInWindow();

			return;
		}

		final RecordRef source = decide(title, pickedSourceId, pickedSourceText, text -> SourceLookup.find(model, text, LOOKUP_LIMIT),
			record -> SourceHandler.getInstance().getDisplayText(record, model), "dialog.record_entry.source", sourceField);
		if(source == null)
			return;

		RecordRef repository = RecordRef.NONE;
		if(source.newName() != null){
			repository = decide(StringUtils.normalizeSpace(repositoryField.getText()), pickedRepositoryId, pickedRepositoryText,
				text -> RepositoryLookup.find(model, text, LOOKUP_LIMIT),
				record -> RepositoryHandler.getInstance().getDisplayText(record, model), "dialog.quick_citation.repository", repositoryField);
			if(repository == null)
				return;
		}

		final String eventDate = eventRow.dateText();
		final List<RecordEntry.Participant> participants = new ArrayList<>();
		final List<RecordPersonRow> entered = new ArrayList<>();
		for(final Map.Entry<RecordTemplate.Slot, List<RecordPersonRow>> entry : rows.entrySet())
			for(final RecordPersonRow row : entry.getValue()){
				if(row.isEmpty())
					continue;
				if(!row.prepare(this, asker))
					return;

				final RecordEntry.Participant participant = row.participant(eventDate, entry.getKey().role());
				participants.add(participant);
				if(RecordEntry.isEntered(participant))
					entered.add(row);
			}

		final String mediaId = (!mediaText.isEmpty() && mediaText.equals(pickedMediaText)? pickedMediaId: null);
		final RecordEntry.Input input = new RecordEntry.Input(template, eventRow.fact(), source, repository, locator, transcript, mediaId,
			StringUtils.trim(pageField.getText()), participants);
		final Entered result;
		try{
			result = committer.commit(input);
		}
		catch(final IllegalArgumentException iae){
			reporter.report(this, iae.getMessage());

			return;
		}
		if(result == null){
			reporter.report(this, I18N.t("dialog.record_entry.empty"));

			return;
		}

		usedIds.add(StringUtils.defaultString(source.existingId()));
		usedIds.add(StringUtils.defaultString(repository.existingId()));
		usedIds.add(StringUtils.defaultString(mediaId));
		lastKindId = template.id();
		lastSeries = seriesCheck.isSelected();
		if(!seriesCheck.isSelected()){
			dispose();

			return;
		}
		remember(entered, result.people());
		next(result, template, title, locator);
	}

	/** Remembers the people that the record named, so that the next records of the series do not ask for them again. */
	private void remember(final List<RecordPersonRow> entered, final List<RecordEntry.People> people){
		if(people.size() == entered.size())
			for(int i = 0; i < people.size(); i ++)
				entered.get(i)
					.remember(people.get(i));
		forgetButton.setEnabled(memory.size() > 0);
	}

	/** Stops using the people of the records already entered (the button of the form). */
	void forgetPeople(){
		memory.clear();
		for(final List<RecordPersonRow> list : rows.values())
			for(final RecordPersonRow row : list)
				row.forgetRemembered();
		forgetButton.setEnabled(false);
	}

	/** Starts the next record of the series: the same source (it exists now), the locator one step on, the people empty. */
	private void next(final Entered entered, final RecordTemplate template, final String title, final String locator){
		if(entered.sourceId() != null){
			pickedSourceId = entered.sourceId();
			pickedSourceText = title;
		}
		LifeFactRow.onEventThread(() -> {
			locatorField.setText(LocatorStepper.next(locator));
			transcriptArea.setText(StringUtils.EMPTY);
			if(!template.isHousehold())
				eventRow.clearDate();
			rebuildPeople();
			statusLabel.setText(entered.summary());
			pack();
		});
		eventRow.focus();
	}

	/**
	 * @param name	The text typed.
	 * @param pickedId	The id of the record chosen with the button.
	 * @param pickedText	The text that the choice put in the field.
	 * @param finder	Finds the records named like the text.
	 * @param display	The text that shows a record.
	 * @param messageKey	The prefix of the keys of the question (the same as the label of the field).
	 * @param field	The field.
	 * @return	The record meant by the text, {@code null} if the user did not decide.
	 */
	private RecordRef decide(final String name, final String pickedId, final String pickedText,
			final Function<String, List<FLEFRecord>> finder, final Function<FLEFRecord, String> display, final String messageKey,
			final Component field){
		if(name.isEmpty())
			return RecordRef.NONE;
		if(pickedId != null && name.equals(pickedText))
			return RecordRef.existing(pickedId);

		final List<FLEFRecord> candidates = finder.apply(name);
		if(candidates.isEmpty())
			return RecordRef.named(name);

		final List<String> options = new ArrayList<>(candidates.size() + 1);
		for(final FLEFRecord candidate : candidates)
			options.add(display.apply(candidate));
		options.add(I18N.tf(messageKey + ".create", name));
		final int index = asker.choose(field, I18N.tf(messageKey + ".choose.message", name), I18N.t(messageKey + ".choose.title"), options);
		if(index < 0)
			return null;

		return (index < candidates.size()? RecordRef.existing(candidates.get(index).getId()): RecordRef.named(name));
	}

	private void pickSource(){
		final FLEFRecord picked = pick(SourceHandler.class);
		if(!SourceHandler.isOfType(picked))
			return;

		pickedSourceId = picked.getId();
		pickedSourceText = StringUtils.normalizeSpace(SourceHandler.getInstance().getDisplayText(picked, model));
		sourceField.setText(pickedSourceText);
	}

	private void pickRepository(){
		final FLEFRecord picked = pick(RepositoryHandler.class);
		if(!RepositoryHandler.isOfType(picked))
			return;

		pickedRepositoryId = picked.getId();
		pickedRepositoryText = StringUtils.normalizeSpace(RepositoryHandler.getInstance().getDisplayText(picked, model));
		repositoryField.setText(pickedRepositoryText);
	}

	private void pickMedia(){
		final FLEFRecord picked = pick(MediaHandler.class);
		if(!MediaHandler.isOfType(picked))
			return;

		pickedMediaId = picked.getId();
		pickedMediaText = StringUtils.normalizeSpace(MediaHandler.getInstance().getDisplayText(picked, model));
		mediaField.setText(pickedMediaText);
	}

	@SuppressWarnings("unchecked")
	private FLEFRecord pick(final Class<? extends RecordTypeHandler<?>> handlerType){
		final FLEFRecord[] picked = {null};
		creations.watch(() -> {
			final RecordSelectionDialog dialog = RecordSelectionDialog.createWithAllowRecordCreation(this, model,
				(record, handler) -> picked[0] = record, handlerType);
			dialog.setVisible(true);
		});

		return picked[0];
	}

	/** The records that a picker made and that no entered record uses (the dialog was cancelled, or another one was chosen) are not left in the file. */
	@Override
	public void dispose(){
		creations.discardExcept(usedIds);
		super.dispose();
	}

	/** A panel that is as wide as the viewport of the scroll pane that holds it. */
	private static final class ViewportWidthPanel extends JPanel implements javax.swing.Scrollable{

		ViewportWidthPanel(final LayoutManager layout){
			super(layout);
		}

		@Override
		public Dimension getPreferredScrollableViewportSize(){
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(final Rectangle visibleRect, final int orientation, final int direction){
			return 20;
		}

		@Override
		public int getScrollableBlockIncrement(final Rectangle visibleRect, final int orientation, final int direction){
			return visibleRect.height;
		}

		@Override
		public boolean getScrollableTracksViewportWidth(){
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight(){
			return false;
		}

	}

}
