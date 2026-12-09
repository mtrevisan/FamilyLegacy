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
import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateShorthandReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.quickentry.AgeToBirth;
import io.github.mtrevisan.familylegacy.quickentry.DateStructureBuilder;
import io.github.mtrevisan.familylegacy.quickentry.FamilyQuickEntry;
import io.github.mtrevisan.familylegacy.quickentry.FullNameParser;
import io.github.mtrevisan.familylegacy.quickentry.HouseholdRelation;
import io.github.mtrevisan.familylegacy.quickentry.IndividualLookup;
import io.github.mtrevisan.familylegacy.quickentry.ParsedName;
import io.github.mtrevisan.familylegacy.quickentry.QuickEntryService;
import io.github.mtrevisan.familylegacy.quickentry.RecordEntry;
import io.github.mtrevisan.familylegacy.quickentry.RecordTemplate;
import io.github.mtrevisan.familylegacy.quickentry.SeriesMemory;
import io.github.mtrevisan.familylegacy.ui.handlers.IndividualHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import net.miginfocom.swing.MigLayout;
import org.apache.commons.lang3.StringUtils;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.UIManager;
import java.awt.Component;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;


/**
 * A person that a record of a register names, as the line of the form: the name as the document writes it, the sex, the age and the
 * occupation if the document says them and, for the people who have them, the father and the mother. Only what was typed is written (a
 * person with nothing in it is not).
 * <p>
 * When the form is confirmed ({@link #prepare}) the individuals of the file with that name are offered: the father of two children
 * baptized one after the other is the same man, and the user says so; nothing is matched silently. In a series the people that the
 * records before named are remembered ({@link SeriesMemory}): the same name is the same person, and the row says so.
 */
public final class RecordPersonRow{

	private static final int LOOKUP_LIMIT = 8;
	private static final String PARTS_SEPARATOR = " \u00B7 ";


	private final FLEFModel model;
	private final RecordTemplate.Slot slot;

	private final SeriesMemory memory;

	private final JPanel panel;
	private final JLabel rememberedLabel = new JLabel();
	private final JLabel namePreview = new JLabel(StringUtils.SPACE);
	private final JComboBox<String> relationCombo = new JComboBox<>();
	private final JTextField nameField = new JTextField(24);
	private final JComboBox<SexType> sexCombo = new JComboBox<>(new SexType[]{SexType.UNKNOWN, SexType.MALE, SexType.FEMALE});
	private final JTextField ageField = new JTextField(4);
	private final JTextField occupationField = new JTextField(14);
	private final RecordPersonRow father;
	private final RecordPersonRow mother;

	/** The individual of the file that the user chose for the name ({@code null}: a new one), and the name it was chosen for. */
	private String chosenId;
	private String decidedFor;
	/** Whether the individual is the one that the series remembers for the name. */
	private boolean remembered;


	/**
	 * @param model	The model (to look for the people of the file).
	 * @param slot	What the record says about the person.
	 */
	public RecordPersonRow(final FLEFModel model, final RecordTemplate.Slot slot){
		this(model, slot, null);
	}

	/**
	 * @param model	The model (to look for the people of the file).
	 * @param slot	What the record says about the person.
	 * @param memory	The people that the series named already ({@code null}: none is remembered).
	 */
	public RecordPersonRow(final FLEFModel model, final RecordTemplate.Slot slot, final SeriesMemory memory){
		this(model, slot, memory, slot.sex(), true);
	}

	private RecordPersonRow(final FLEFModel model, final RecordTemplate.Slot slot, final SeriesMemory memory, final SexType sex,
			final boolean showSex){
		this.model = model;
		this.slot = slot;
		this.memory = memory;
		panel = new JPanel(new MigLayout("ins 0,hidemode 3,fillx,gapy 3",
			(slot.relation()? "[]rel[]rel": StringUtils.EMPTY) + "[]rel[grow,fill]rel[]rel[]rel[]rel[]rel[]rel[]"));

		nameField.setToolTipText(I18N.t("dialog.quick_entry.full_name.tooltip"));
		sexCombo.setToolTipText(I18N.t("dialog.individual.sex"));
		sexCombo.setSelectedItem(sex);
		sexCombo.setRenderer(new DefaultListCellRenderer(){
			@Override
			public Component getListCellRendererComponent(final JList<?> list, final Object value, final int index, final boolean isSelected,
					final boolean cellHasFocus){
				return super.getListCellRendererComponent(list, I18N.t("enum.individual.sex." + ((SexType)value).name().toLowerCase(Locale.ROOT)),
					index, isSelected, cellHasFocus);
			}
		});
		ageField.setToolTipText(I18N.t("dialog.record_entry.age.tooltip"));
		occupationField.setToolTipText(I18N.t("dialog.quick_entry.occupation.tooltip"));

		if(slot.relation()){
			for(final HouseholdRelation relation : HouseholdRelation.offered())
				relationCombo.addItem(relation.label());
			relationCombo.setEditable(true);
			relationCombo.setSelectedItem(StringUtils.EMPTY);
			((JTextField)relationCombo.getEditor().getEditorComponent()).setColumns(8);
			relationCombo.setToolTipText(I18N.t("dialog.record_entry.relation.tooltip"));
			panel.add(GUIHelper.labelFor(I18N.l("dialog.record_entry.relation"), relationCombo));
			panel.add(relationCombo);
		}
		rememberedLabel.setVisible(false);
		namePreview.setVisible(false);
		namePreview.setForeground(UIManager.getColor("Label.disabledForeground"));
		LifeFactRow.listen(nameField, this::updateNamePreview);
		rememberedLabel.setToolTipText(I18N.t("dialog.record_entry.remembered.tooltip"));
		nameField.addFocusListener(new FocusAdapter(){
			@Override
			public void focusLost(final FocusEvent e){
				applyMemory();
			}
		});
		panel.add(GUIHelper.labelFor(I18N.l("dialog.quick_entry.full_name"), nameField));
		panel.add(nameField, "growx");
		panel.add(sexCombo);
		sexCombo.setVisible(showSex);
		if(slot.age()){
			panel.add(GUIHelper.labelFor(I18N.l("dialog.record_entry.age"), ageField));
			panel.add(ageField);
		}
		if(slot.occupation()){
			panel.add(GUIHelper.labelFor(I18N.l("dialog.quick_entry.occupation"), occupationField));
			panel.add(occupationField);
		}
		panel.add(new JLabel(), "wrap");
		panel.add(namePreview, "span,wrap");
		panel.add(rememberedLabel, "span,wrap");

		if(slot.parents()){
			final RecordTemplate.Slot parentSlot = new RecordTemplate.Slot("parent", null, null, SexType.UNKNOWN, 1, false, false, true, true);
			father = new RecordPersonRow(model, parentSlot, memory, SexType.MALE, false);
			mother = new RecordPersonRow(model, parentSlot, memory, SexType.FEMALE, false);
			addParent("dialog.family_entry.father", father);
			addParent("dialog.family_entry.mother", mother);
		}
		else{
			father = null;
			mother = null;
		}
	}


	private void addParent(final String titleKey, final RecordPersonRow parent){
		final JPanel block = new JPanel(new MigLayout("ins 0 0 0 0", "[grow,fill]"));
		block.setBorder(BorderFactory.createTitledBorder(I18N.t(titleKey)));
		block.add(parent.panel, "growx");
		panel.add(block, "span,growx,wrap");
	}


	/** Tells, under the field, how the name will be split (nothing while there is nothing typed). */
	private void updateNamePreview(){
		final ParsedName name = FullNameParser.parse(nameField.getText());
		final boolean visible = !name.isEmpty();
		if(visible){
			final StringJoiner parts = new StringJoiner(PARTS_SEPARATOR);
			for(final ParsedName.Part part : name.parts())
				parts.add(I18N.t("enum.part.type." + part.type()) + StringUtils.SPACE + part.value());
			namePreview.setText(I18N.tf("dialog.quick_entry.full_name.preview", parts.toString()));
		}
		if(namePreview.isVisible() != visible){
			namePreview.setVisible(visible);
			panel.revalidate();
			panel.repaint();
		}
	}

	/** @return	The text that tells how the name is split ({@code null} while nothing is typed). */
	String namePreviewText(){
		return (namePreview.isVisible()? namePreview.getText(): null);
	}

	/** @return	The component to put in the form. */
	public JPanel component(){
		return panel;
	}

	/** @return	The slot of the record that the row is for. */
	public RecordTemplate.Slot slot(){
		return slot;
	}

	/** Puts the focus on the field of the name. */
	public void focus(){
		nameField.requestFocusInWindow();
	}

	/** @return	Whether nothing has been typed in the row (the sex that the slot expects does not count), the parents included. */
	public boolean isEmpty(){
		return (isBlank() && (father == null || father.isEmpty()) && (mother == null || mother.isEmpty()));
	}

	private boolean isBlank(){
		return (StringUtils.isBlank(nameField.getText()) && StringUtils.isBlank(ageField.getText())
			&& StringUtils.isBlank(occupationField.getText()));
	}

	/**
	 * Asks the user, for each person of the row with a name that an individual of the file has, whether it is that individual.
	 *
	 * @param parent	The component that the question is shown over.
	 * @param asker	Asks the user to pick one of the options.
	 * @return	Whether the user decided for everybody ({@code false}: the question was dismissed, the form stays open).
	 */
	public boolean prepare(final Component parent, final LifeFactRow.Asker asker){
		if(!decide(parent, asker))
			return false;

		return ((father == null || father.decide(parent, asker)) && (mother == null || mother.decide(parent, asker)));
	}

	/**
	 * Uses the individual that the series remembers for the name typed (and says so); a name that is not remembered, or that was changed,
	 * is left to the question.
	 */
	private void applyMemory(){
		if(memory == null)
			return;

		final ParsedName name = FullNameParser.parse(nameField.getText());
		final String id = (name.isEmpty()? null: memory.recall(name.fullName()));
		final FLEFRecord record = (id != null? model.getRecordById(id): null);
		if(id != null && record == null)
			memory.forget(id);
		if(record != null){
			chosenId = id;
			decidedFor = name.fullName();
			remembered = true;
			LifeFactRow.onEventThread(() -> {
				rememberedLabel.setText(I18N.tf("dialog.record_entry.remembered", IndividualHandler.getInstance().getDisplayText(record, model)));
				rememberedLabel.setVisible(true);
				panel.revalidate();
			});
		}
		else if(remembered)
			clearRemembered();
	}

	private void clearRemembered(){
		remembered = false;
		chosenId = null;
		decidedFor = null;
		LifeFactRow.onEventThread(() -> {
			rememberedLabel.setVisible(false);
			panel.revalidate();
		});
	}

	/** Stops using the people that the series remembers: what was chosen because of it is asked again. */
	public void forgetRemembered(){
		if(remembered)
			clearRemembered();
		if(father != null)
			father.forgetRemembered();
		if(mother != null)
			mother.forgetRemembered();
	}

	/**
	 * Remembers, in the series, who the people of the row are (after the record was written).
	 *
	 * @param people	The individuals that the entry wrote for the row.
	 */
	public void remember(final RecordEntry.People people){
		if(memory == null || people == null)
			return;

		memory.remember(FullNameParser.parse(nameField.getText()).fullName(), people.personId());
		if(father != null)
			memory.remember(FullNameParser.parse(father.nameField.getText()).fullName(), people.fatherId());
		if(mother != null)
			memory.remember(FullNameParser.parse(mother.nameField.getText()).fullName(), people.motherId());
	}

	private boolean decide(final Component parent, final LifeFactRow.Asker asker){
		applyMemory();
		final ParsedName name = FullNameParser.parse(nameField.getText());
		final String text = name.fullName();
		if(text.equals(decidedFor))
			return true;

		chosenId = null;
		if(!name.isEmpty()){
			final List<FLEFRecord> candidates = IndividualLookup.find(model, name, LOOKUP_LIMIT);
			if(!candidates.isEmpty()){
				final IndividualHandler handler = IndividualHandler.getInstance();
				final List<String> options = new ArrayList<>(candidates.size() + 1);
				for(final FLEFRecord candidate : candidates)
					options.add(handler.getDisplayText(candidate, model));
				options.add(I18N.tf("dialog.record_entry.person.create", text));
				final int index = asker.choose(parent, I18N.tf("dialog.record_entry.person.choose.message", text),
					I18N.t("dialog.record_entry.person.choose.title"), options);
				if(index < 0)
					return false;

				if(index < candidates.size())
					chosenId = candidates.get(index).getId();
			}
		}
		decidedFor = text;
		return true;
	}

	/**
	 * @param eventDate	The date of the record as typed (the age is counted from its year).
	 * @param role	The role of the person in the event.
	 * @return	The participant as it was typed, with the people that the choices of {@link #prepare} settled.
	 */
	public RecordEntry.Participant participant(final String eventDate, final String role){
		return new RecordEntry.Participant(role, entry(eventDate), (father != null && !father.isBlank()? father.entry(eventDate): null),
			(mother != null && !mother.isBlank()? mother.entry(eventDate): null), relationText());
	}

	private RecordEntry.PersonEntry entry(final String eventDate){
		if(chosenId != null)
			return new RecordEntry.PersonEntry(FamilyQuickEntry.Person.existing(chosenId));

		final SexType sex = (SexType)sexCombo.getSelectedItem();
		return new RecordEntry.PersonEntry(new FamilyQuickEntry.Person(null, FullNameParser.parse(nameField.getText()), sex,
			birthFromAge(eventDate)), occupationField.getText());
	}

	/** @return	The birth that the age implies ({@link QuickEntryService.LifeFact#NONE} if there is no age, or no year in the date). */
	private QuickEntryService.LifeFact birthFromAge(final String eventDate){
		final String shorthand = AgeToBirth.birthShorthand(eventDate, ageField.getText());
		if(shorthand == null)
			return QuickEntryService.LifeFact.NONE;

		try{
			return new QuickEntryService.LifeFact(DateStructureBuilder.fromShorthand(shorthand, null), QuickEntryService.PlaceRef.NONE);
		}
		catch(final DateShorthandReader.SyntaxException se){
			return QuickEntryService.LifeFact.NONE;
		}
	}


	/** @return	What the relation to the head of the household says (blank if the slot has no relation, or nothing is said). */
	private String relationText(){
		return (slot.relation()? StringUtils.trimToEmpty(String.valueOf(relationCombo.getEditor().getItem())): StringUtils.EMPTY);
	}

	/** Types the relation to the head (what the user would type). */
	void setRelation(final String relation){
		LifeFactRow.onEventThread(() -> relationCombo.setSelectedItem(relation));
	}

	/** @return	The relation to the head, as it is typed. */
	String relation(){
		return relationText();
	}

	/** @return	Whether the row uses the person that the series remembers. */
	boolean isRemembered(){
		return remembered;
	}

	/** @return	The text that says who is remembered ({@code null} if nobody). */
	String rememberedText(){
		return (remembered? rememberedLabel.getText(): null);
	}

	/** Types the full name (what the user would type). */
	void setFullName(final String name){
		LifeFactRow.onEventThread(() -> nameField.setText(name));
	}

	/** Types the age (what the user would type). */
	void setAge(final String age){
		LifeFactRow.onEventThread(() -> ageField.setText(age));
	}

	/** Types the occupation (what the user would type). */
	void setOccupation(final String occupation){
		LifeFactRow.onEventThread(() -> occupationField.setText(occupation));
	}

	/** @return	The row of the father ({@code null} if the slot has no parents). */
	RecordPersonRow fatherRow(){
		return father;
	}

	/** @return	The row of the mother ({@code null} if the slot has no parents). */
	RecordPersonRow motherRow(){
		return mother;
	}

}
