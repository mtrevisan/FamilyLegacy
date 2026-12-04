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
import io.github.mtrevisan.familylegacy.io.model.readers.HistoricEventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateReader;
import io.github.mtrevisan.familylegacy.search.SearchCriteria;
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
 * Filter panel for HistoricEvent records: type, title, date, and location.
 */
public class HistoricEventFilterPanel extends JPanel implements RecordFilterPanel{

	private final JComboBox<String> typeCombo = ComboBoxSearch.localized(new JComboBox<>(GUIHelper.fillCombo(HistoricEventReader.TYPES, I18N.t("search.combo.any"))), "enum.historic_event.type");
	private final JTextField titleField = new JTextField(20);
	private final JTextField dateField = new JTextField(10);
	private final BoundComboBox<String> calendarCombo = new BoundComboBox<>(DateReader.TAG_CALENDAR, DateReader.CALENDARS);
	private final JTextField locationField = new JTextField(20);

	private final Consumer<SearchCriteria> onChanged;


	public HistoricEventFilterPanel(final Consumer<SearchCriteria> onChanged){
		this.onChanged = onChanged;

		initComponents();

		setupListeners();
	}


	private void initComponents(){
		setLayout(new MigLayout("wrap 2,gap 5", "[][grow,fill]", "[]"));
		setBorder(BorderFactory.createTitledBorder(I18N.tf("dialog.search_filter.title", I18N.t("dialog.component.historic.events"))));

		calendarCombo.setI18NPrefix("enum.date.calendar");

		add(GUIHelper.labelFor(I18N.l("dialog.historic_event.type"), typeCombo));
		add(typeCombo, "growx");
		add(GUIHelper.labelFor(I18N.l("dialog.historic_event.title"), titleField));
		add(titleField, "growx");
		add(GUIHelper.labelFor(I18N.l("dialog.historic_event.date"), dateField));
		add(dateField, "growx");
		add(new DateFieldMessage(dateField, () -> (String)calendarCombo.getSelectedItem(), true).followCalendar(calendarCombo), "span 2,growx,hidemode 3");
		add(GUIHelper.labelFor(I18N.l("search.date.calendar.from"), calendarCombo));
		add(calendarCombo, "growx");
		add(GUIHelper.labelFor(I18N.l("dialog.place"), locationField));
		add(locationField, "growx");
	}

	private void setupListeners(){
		typeCombo.addActionListener(e -> fireChanged());
		calendarCombo.addActionListener(e -> fireChanged());

		final DocumentListener docListener = new DocumentChangeListener(this::fireChanged);

		titleField.getDocument()
			.addDocumentListener(docListener);
		dateField.getDocument()
			.addDocumentListener(docListener);
		//the calendar has a meaning only for a date that is written
		DateFieldMessage.enableCalendarWithDate(calendarCombo, () -> !dateField.getText().isBlank(), dateField);
		locationField.getDocument()
			.addDocumentListener(docListener);
	}

	private void fireChanged(){
		if(onChanged != null)
			onChanged.accept(null);
	}

	@Override
	public Map<String, String> getFilters(){
		final Map<String, String> filters = new HashMap<>();
		filters.put(HistoricEventReader.TAG_TYPE, getType());
		filters.put(HistoricEventReader.TAG_TITLE, getTitle());
		filters.put(HistoricEventReader.TAG_DATE, getDate());
		filters.put(DateReader.TAG_CALENDAR, getCalendar());
		filters.put(HistoricEventReader.TAG_PLACE, getPlace());
		return filters;
	}

	public String getType(){
		return (typeCombo.getSelectedIndex() == 0? null: (String)typeCombo.getSelectedItem());
	}

	public String getTitle(){
		return titleField.getText()
			.trim();
	}

	public String getDate(){
		return dateField.getText()
			.trim();
	}

	public String getCalendar(){
		return (String)calendarCombo.getSelectedItem();
	}

	public String getPlace(){
		return locationField.getText()
			.trim();
	}

}
