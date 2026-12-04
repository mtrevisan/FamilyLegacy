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
package io.github.mtrevisan.familylegacy.ui.components.searches.strategies;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateReader;
import io.github.mtrevisan.familylegacy.search.SearchCriteria;
import io.github.mtrevisan.familylegacy.search.strategies.IndividualSearchStrategy;
import io.github.mtrevisan.familylegacy.ui.bindings.BoundComboBox;
import io.github.mtrevisan.familylegacy.ui.bindings.ComboBoxSearch;
import io.github.mtrevisan.familylegacy.ui.components.searches.RecordFilterPanel;
import io.github.mtrevisan.familylegacy.ui.helpers.DateFieldMessage;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.event.DocumentListener;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;


/**
 * Filter panel for Individual records: event type, date range, location.
 */
public class IndividualFilterPanel extends JPanel implements RecordFilterPanel{

	private final JComboBox<String> sexCombo = ComboBoxSearch.localized(new JComboBox<>(GUIHelper.fillCombo(IndividualReader.SEXES, I18N.t("search.combo.any"))), "enum.individual.sex");
	private final JComboBox<String> eventTypeCombo = ComboBoxSearch.localized(new JComboBox<>(GUIHelper.fillCombo(EventReader.TYPES, I18N.t("search.combo.any"))), "enum.event.type");
	private final JTextField dateFromField = new JTextField(10);
	private final BoundComboBox<String> calendarFromCombo = new BoundComboBox<>(DateReader.TAG_CALENDAR, DateReader.CALENDARS);
	private final JTextField dateToField = new JTextField(10);
	private final BoundComboBox<String> calendarToCombo = new BoundComboBox<>(DateReader.TAG_CALENDAR, DateReader.CALENDARS);
	private final JTextField placeField = new JTextField(20);

	private final Consumer<SearchCriteria> onChanged;


	public IndividualFilterPanel(final Consumer<SearchCriteria> onChanged){
		this.onChanged = onChanged;

		initComponents();

		setupListeners();
	}


	private void initComponents(){
		setLayout(new MigLayout("wrap 2,gap 5", "[][grow,fill]", "[]"));
		setBorder(BorderFactory.createTitledBorder(I18N.tf("dialog.search_filter.title", I18N.t("dialog.component.individuals"))));

		calendarFromCombo.setI18NPrefix("enum.date.calendar");
		calendarToCombo.setI18NPrefix("enum.date.calendar");

		add(GUIHelper.labelFor(I18N.l("dialog.individual.sex"), sexCombo));
		add(sexCombo, "growx");
		add(GUIHelper.labelFor(I18N.l("dialog.event.type.extended"), eventTypeCombo));
		add(eventTypeCombo, "growx");
		add(GUIHelper.labelFor(I18N.l("search.date.from"), dateFromField));
		add(dateFromField, "growx");
		add(new DateFieldMessage(dateFromField, () -> (String)calendarFromCombo.getSelectedItem(), true).followCalendar(calendarFromCombo), "span 2,growx,hidemode 3");
		add(GUIHelper.labelFor(I18N.l("search.date.calendar.from"), calendarFromCombo));
		add(calendarFromCombo, "growx");
		add(GUIHelper.labelFor(I18N.l("search.date.to"), dateToField));
		add(dateToField, "growx");
		add(new DateFieldMessage(dateToField, () -> (String)calendarToCombo.getSelectedItem(), true).followCalendar(calendarToCombo), "span 2,growx,hidemode 3");
		add(GUIHelper.labelFor(I18N.l("search.date.calendar.to"), calendarToCombo));
		add(calendarToCombo, "growx");
		add(GUIHelper.labelFor(I18N.l("search.place"), placeField));
		add(placeField, "growx");
	}

	private void setupListeners(){
		sexCombo.addActionListener(e -> fireChanged());
		eventTypeCombo.addActionListener(e -> fireChanged());


		final DocumentListener docListener = new DocumentChangeListener(this::fireChanged);

		dateFromField.getDocument()
			.addDocumentListener(docListener);
		calendarFromCombo.addActionListener(e -> fireChanged());
		dateToField.getDocument()
			.addDocumentListener(docListener);
		calendarToCombo.addActionListener(e -> fireChanged());
		placeField.getDocument()
			.addDocumentListener(docListener);

		//the calendar has a meaning only for a date that is written
		DateFieldMessage.enableCalendarWithDate(calendarFromCombo, () -> !dateFromField.getText().isBlank(), dateFromField);
		DateFieldMessage.enableCalendarWithDate(calendarToCombo, () -> !dateToField.getText().isBlank(), dateToField);
	}

	private void fireChanged(){
		if(onChanged != null)
			// The actual criteria update is handled by the parent dialog.
			// We just notify that something changed.
			onChanged.accept(null);
	}

	@Override
	public Map<String, String> getFilters(){
		final Map<String, String> filters = new HashMap<>();
		filters.put(IndividualSearchStrategy.KEY_SEX, getSex());
		filters.put(EventReader.TAG_TYPE, getEventType());
		filters.put(IndividualSearchStrategy.KEY_DATE_FROM, getEventDateFrom());
		filters.put(IndividualSearchStrategy.KEY_CALENDAR_FROM, getEventCalendarFrom());
		filters.put(IndividualSearchStrategy.KEY_DATE_TO, getEventDateTo());
		filters.put(IndividualSearchStrategy.KEY_CALENDAR_TO, getEventCalendarTo());
		filters.put(EventReader.TAG_PLACE, getEventPlace());
		return filters;
	}

	private static void select(final JComboBox<String> combo, final String value){
		if(value == null)
			combo.setSelectedIndex(0);
		else
			combo.setSelectedItem(value);
	}

	@Override
	public void setFilters(final Map<String, String> filters){
		select(sexCombo, filters.get(IndividualSearchStrategy.KEY_SEX));
		select(eventTypeCombo, filters.get(EventReader.TAG_TYPE));
		dateFromField.setText(filters.getOrDefault(IndividualSearchStrategy.KEY_DATE_FROM, ""));
		if(filters.get(IndividualSearchStrategy.KEY_CALENDAR_FROM) != null)
			calendarFromCombo.setSelectedItem(filters.get(IndividualSearchStrategy.KEY_CALENDAR_FROM));
		dateToField.setText(filters.getOrDefault(IndividualSearchStrategy.KEY_DATE_TO, ""));
		if(filters.get(IndividualSearchStrategy.KEY_CALENDAR_TO) != null)
			calendarToCombo.setSelectedItem(filters.get(IndividualSearchStrategy.KEY_CALENDAR_TO));
		placeField.setText(filters.getOrDefault(EventReader.TAG_PLACE, ""));
	}

	/** Selects the sex and does not let the user change it. */
	public void lockSex(final String sex){
		sexCombo.setSelectedItem(sex);
		sexCombo.setEnabled(false);
	}

	// Getters for the parent to read values
	public String getSex(){
		return (sexCombo.getSelectedIndex() == 0? null: (String)sexCombo.getSelectedItem());
	}

	public String getEventType(){
		return (eventTypeCombo.getSelectedIndex() == 0? null: (String)eventTypeCombo.getSelectedItem());
	}

	public String getEventDateFrom(){
		return dateFromField.getText()
			.trim();
	}

	public String getEventCalendarFrom(){
		return (String)calendarFromCombo.getSelectedItem();
	}

	public String getEventDateTo(){
		return dateToField.getText()
			.trim();
	}

	public String getEventCalendarTo(){
		return (String)calendarToCombo.getSelectedItem();
	}

	public String getEventPlace(){
		return placeField.getText()
			.trim();
	}

}
