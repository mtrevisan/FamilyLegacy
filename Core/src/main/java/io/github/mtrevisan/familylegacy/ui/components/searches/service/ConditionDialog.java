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
package io.github.mtrevisan.familylegacy.ui.components.searches.service;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import io.github.mtrevisan.familylegacy.search.query.QueryEdit;
import io.github.mtrevisan.familylegacy.search.query.QueryNode;
import io.github.mtrevisan.familylegacy.ui.helpers.DialogChangeGuard;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import net.miginfocom.swing.MigLayout;
import org.apache.commons.lang3.StringUtils;

import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.CardLayout;
import java.awt.Window;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.TreeSet;


/**
 * Asks for one condition of a search: its kind (a name, a sex, a tag, a date, a place, something the individual has, an attribute, a
 * relative) and what it needs. It returns the condition, or {@code null} if the user cancels (ESC); the condition on the relatives comes
 * back with a group with no items in it, to be filled with the conditions the relative must hold.
 */
final class ConditionDialog extends JDialog{

	/** The kinds of condition the dialog offers, in the order it lists them. */
	enum Kind{
		NAME, SEX, TAG, EVENT_DATE, EVENT_PLACE, HAS, ATTRIBUTE, RELATIVE;

		String label(){
			return I18N.t("query.kind." + name().toLowerCase(Locale.ROOT));
		}

		/** @return	The kind of a condition, {@code null} for the ones that are not a single condition (a group, a negation). */
		static Kind of(final QueryNode node){
			return switch(node){
				case QueryNode.Name ignored -> NAME;
				case QueryNode.Sex ignored -> SEX;
				case QueryNode.Tag ignored -> TAG;
				case QueryNode.EventDate ignored -> EVENT_DATE;
				case QueryNode.EventPlace ignored -> EVENT_PLACE;
				case QueryNode.Has ignored -> HAS;
				case QueryNode.Attribute ignored -> ATTRIBUTE;
				case QueryNode.Relative ignored -> RELATIVE;
				default -> null;
			};
		}
	}

	/** A value of a combo box with the text it is shown with. */
	private record Choice<T>(T value, String text){

		@Override
		public String toString(){
			return text;
		}

	}


	private static final String ANY_EVENT = "";

	private final JComboBox<Kind> kindCombo = new JComboBox<>(Kind.values());
	private final CardLayout cards = new CardLayout();
	private final JPanel cardPanel = new JPanel(cards);

	private final JTextField nameField = new JTextField(24);
	private final JComboBox<Choice<SexType>> sexCombo = new JComboBox<>();
	private final JComboBox<String> tagCombo = new JComboBox<>();
	private final JComboBox<Choice<String>> dateEventCombo = new JComboBox<>();
	private final JTextField fromYearField = new JTextField(6);
	private final JTextField toYearField = new JTextField(6);
	private final JComboBox<Choice<QueryNode.DateMatch>> matchCombo = new JComboBox<>();
	private final JComboBox<Choice<String>> placeEventCombo = new JComboBox<>();
	private final JTextField placeField = new JTextField(24);
	private final JComboBox<Choice<QueryNode.Fact>> factCombo = new JComboBox<>();
	private final JComboBox<Choice<String>> attributeCombo = new JComboBox<>();
	private final JTextField attributeValueField = new JTextField(24);
	private final JComboBox<Choice<QueryNode.Relation>> relationCombo = new JComboBox<>();

	private QueryNode result;


	private ConditionDialog(final Window owner, final FLEFModel model, final QueryNode initial){
		super(owner, I18N.t("query.condition.title"), ModalityType.APPLICATION_MODAL);

		fill(model);
		initComponents();
		if(initial != null)
			load(initial);

		pack();
		setLocationRelativeTo(owner);
	}


	/**
	 * @param owner	The window the dialog is shown over.
	 * @param model	The model (the tags of its records are offered).
	 * @param initial	The condition to edit, {@code null} to make a new one.
	 * @return	The condition the user made, {@code null} if the user cancelled.
	 */
	static QueryNode showAndGet(final Window owner, final FLEFModel model, final QueryNode initial){
		final ConditionDialog dialog = new ConditionDialog(owner, model, initial);
		dialog.setVisible(true);
		return dialog.result;
	}


	private void fill(final FLEFModel model){
		for(final SexType sex : SexType.values())
			sexCombo.addItem(new Choice<>(sex, QueryLabels.sex(sex)));

		final TreeSet<String> tags = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
		model.tags()
			.snapshot()
			.values()
			.forEach(tags::addAll);
		tags.forEach(tagCombo::addItem);
		tagCombo.setEditable(true);
		tagCombo.setSelectedItem(StringUtils.EMPTY);

		for(final JComboBox<Choice<String>> combo : List.of(dateEventCombo, placeEventCombo)){
			combo.addItem(new Choice<>(ANY_EVENT, QueryLabels.event(null)));
			for(final String type : EventReader.typesCommonFirst())
				combo.addItem(new Choice<>(type, QueryLabels.event(type)));
		}

		for(final QueryNode.DateMatch match : QueryNode.DateMatch.values())
			matchCombo.addItem(new Choice<>(match, QueryLabels.match(match)));
		for(final QueryNode.Fact fact : QueryNode.Fact.values())
			factCombo.addItem(new Choice<>(fact, QueryLabels.fact(fact)));
		for(final QueryNode.Relation relation : QueryNode.Relation.values())
			relationCombo.addItem(new Choice<>(relation, QueryLabels.relation(relation)));

		for(final String type : IndividualAttributeReader.TYPES)
			if(!IndividualAttributeReader.ENUM_TYPE_SEX.equals(type))
				attributeCombo.addItem(new Choice<>(type, QueryLabels.attribute(type)));
	}

	private void initComponents(){
		kindCombo.setRenderer((list, value, index, selected, focus) -> {
			final JLabel label = new JLabel(value.label());
			label.setOpaque(true);
			label.setBackground(selected? list.getSelectionBackground(): list.getBackground());
			label.setForeground(selected? list.getSelectionForeground(): list.getForeground());
			return label;
		});
		kindCombo.addActionListener(e -> cards.show(cardPanel, ((Kind)kindCombo.getSelectedItem()).name()));

		cardPanel.add(card("query.field.words", nameField), Kind.NAME.name());
		cardPanel.add(card("query.field.sex", sexCombo), Kind.SEX.name());
		cardPanel.add(card("query.field.tag", tagCombo), Kind.TAG.name());
		cardPanel.add(card("query.field.event", dateEventCombo, "query.field.from_year", fromYearField, "query.field.to_year", toYearField,
			"query.field.match", matchCombo), Kind.EVENT_DATE.name());
		cardPanel.add(card("query.field.event", placeEventCombo, "query.field.place", placeField), Kind.EVENT_PLACE.name());
		cardPanel.add(card("query.field.fact", factCombo), Kind.HAS.name());
		cardPanel.add(card("query.field.attribute", attributeCombo, "query.field.value", attributeValueField), Kind.ATTRIBUTE.name());
		cardPanel.add(card("query.field.relation", relationCombo), Kind.RELATIVE.name());
		cards.show(cardPanel, Kind.NAME.name());

		fromYearField.setToolTipText(I18N.t("query.field.year.tooltip"));
		toYearField.setToolTipText(I18N.t("query.field.year.tooltip"));
		matchCombo.setToolTipText(GUIHelper.tooltipHtml(I18N.t("query.match.within.tooltip"), I18N.t("query.match.overlaps.tooltip")));
		attributeCombo.setEditable(false);

		final JPanel buttons = GUIHelper.createButtonPanel(this, this::accept, DialogChangeGuard.guard(this, this::dispose));

		setLayout(new MigLayout("insets " + GUIHelper.DIALOG_MARGIN + ",wrap 1", "[grow,fill,360::]", "[]10[]10[]"));
		add(new JLabel(I18N.t("query.condition.hint")));
		final JPanel kindPanel = new JPanel(new MigLayout("insets 0", "[]10[grow,fill]"));
		kindPanel.add(GUIHelper.labelFor(I18N.l("query.field.kind"), kindCombo));
		kindPanel.add(kindCombo);
		add(kindPanel);
		add(cardPanel);
		add(buttons, "align trailing");
	}

	/**
	 * @param rows	Pairs of the key of a label and the field it names.
	 * @return	The fields, one under the other, each with its label.
	 */
	private static JPanel card(final Object... rows){
		final JPanel panel = new JPanel(new MigLayout("insets 0,wrap 2", "[]10[grow,fill]"));
		for(int i = 0; i < rows.length; i += 2){
			panel.add(GUIHelper.labelFor(I18N.l((String)rows[i]), (JComponent)rows[i + 1]));
			panel.add((JComponent)rows[i + 1]);
		}
		return panel;
	}


	private void load(final QueryNode node){
		final Kind kind = Kind.of(node);
		if(kind == null)
			return;

		kindCombo.setSelectedItem(kind);
		switch(node){
			case QueryNode.Name name -> nameField.setText(name.text());
			case QueryNode.Sex sex -> select(sexCombo, sex.sex());
			case QueryNode.Tag tag -> tagCombo.setSelectedItem(tag.tag());
			case QueryNode.EventDate date -> {
				select(dateEventCombo,  Objects.toString(date.event(), ANY_EVENT));
				fromYearField.setText(date.fromYear() != null? Integer.toString(date.fromYear()): StringUtils.EMPTY);
				toYearField.setText(date.toYear() != null? Integer.toString(date.toYear()): StringUtils.EMPTY);
				select(matchCombo, date.match());
			}
			case QueryNode.EventPlace place -> {
				select(placeEventCombo,  Objects.toString(place.event(), ANY_EVENT));
				placeField.setText(place.place());
			}
			case QueryNode.Has has -> select(factCombo, has.fact());
			case QueryNode.Attribute attribute -> {
				select(attributeCombo, attribute.attribute());
				attributeValueField.setText(StringUtils.defaultString(attribute.value()));
			}
			case QueryNode.Relative relative -> select(relationCombo, relative.relation());
			default -> {
				//(not a single condition: nothing to load)
			}
		}
	}

	private static <T> void select(final JComboBox<Choice<T>> combo, final T value){
		for(int i = 0; i < combo.getItemCount(); i ++)
			if(combo.getItemAt(i).value().equals(value)){
				combo.setSelectedIndex(i);
				return;
			}
		//(a type the file has but the list does not: it is added, so that editing the condition does not lose it)
		if(value instanceof String text && !text.isEmpty()){
			@SuppressWarnings("unchecked")
			final Choice<T> extra = (Choice<T>)new Choice<>(text, text);
			combo.addItem(extra);
			combo.setSelectedItem(extra);
		}
	}


	private void accept(){
		final Kind kind = (Kind)kindCombo.getSelectedItem();
		try{
			result = switch(kind){
				case NAME -> new QueryNode.Name(nameField.getText());
				case SEX -> new QueryNode.Sex(value(sexCombo));
				case TAG -> new QueryNode.Tag((String)tagCombo.getEditor().getItem());
				case EVENT_DATE -> new QueryNode.EventDate(emptyToNull(value(dateEventCombo)), year(fromYearField), year(toYearField),
					value(matchCombo));
				case EVENT_PLACE -> new QueryNode.EventPlace(emptyToNull(value(placeEventCombo)), placeField.getText());
				case HAS -> new QueryNode.Has(value(factCombo));
				case ATTRIBUTE -> new QueryNode.Attribute(value(attributeCombo), attributeValueField.getText());
				case RELATIVE -> new QueryNode.Relative(value(relationCombo), QueryEdit.empty());
			};
			dispose();
		}
		catch(final IllegalArgumentException e){
			result = null;
			MessageDialogs.show(this, message(kind, e), I18N.t("query.condition.title"), JOptionPane.WARNING_MESSAGE);
		}
	}

	/** @return	What is wrong, for the user: the problems the conditions can have are told in the words of the dialog, not of the code. */
	private static String message(final Kind kind, final IllegalArgumentException error){
		return switch(kind){
			case NAME, EVENT_PLACE, TAG -> I18N.t("query.error.text");
			case EVENT_DATE -> I18N.t("query.error.years");
			default -> StringUtils.defaultString(error.getMessage());
		};
	}

	private static <T> T value(final JComboBox<Choice<T>> combo){
		@SuppressWarnings("unchecked")
		final Choice<T> choice = (Choice<T>)combo.getSelectedItem();
		return choice.value();
	}

	private static String emptyToNull(final String text){
		return (text == null || text.isEmpty()? null: text);
	}

	/** @return	The year typed, {@code null} if the field is empty. */
	private static Integer year(final JTextField field){
		final String text = field.getText().strip();
		if(text.isEmpty())
			return null;

		try{
			return Integer.valueOf(text);
		}
		catch(final NumberFormatException e){
			throw new IllegalArgumentException("Not a year: " + text, e);
		}
	}

}
