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
import io.github.mtrevisan.familylegacy.io.model.readers.CulturalNormReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateReader;
import io.github.mtrevisan.familylegacy.search.SearchCriteria;
import io.github.mtrevisan.familylegacy.search.strategies.CulturalNormSearchStrategy;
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
 * Filter panel for CulturalNorm records: title, rule type, place, and validity date range.
 */
public class CulturalNormFilterPanel extends JPanel implements RecordFilterPanel{

	private final JTextField titleField = new JTextField(20);
	private final JComboBox<String> ruleTypeCombo = ComboBoxSearch.localized(new JComboBox<>(GUIHelper.fillCombo(CulturalNormReader.TYPES, I18N.t("search.combo.any"))), "enum.cultural_norm.rule_type");
	private final JTextField placeField = new JTextField(20);
	private final JTextField dateFromField = new JTextField(10);
	private final BoundComboBox<String> calendarFromCombo = new BoundComboBox<>(DateReader.TAG_CALENDAR, DateReader.CALENDARS);
	private final JTextField dateToField = new JTextField(10);
	private final BoundComboBox<String> calendarToCombo = new BoundComboBox<>(DateReader.TAG_CALENDAR, DateReader.CALENDARS);

	private final Consumer<SearchCriteria> onChanged;


	public CulturalNormFilterPanel(final Consumer<SearchCriteria> onChanged){
		this.onChanged = onChanged;

		initComponents();

		setupListeners();
	}


	private void initComponents(){
		setLayout(new MigLayout("wrap 2,gap 5", "[][grow,fill]", "[]"));
		setBorder(BorderFactory.createTitledBorder(I18N.tf("dialog.search_filter.title", I18N.t("dialog.component.cultural.norms"))));

		calendarFromCombo.setI18NPrefix("enum.date.calendar");
		calendarToCombo.setI18NPrefix("enum.date.calendar");

		add(GUIHelper.labelFor(I18N.l("dialog.cultural_norm.title"), titleField));
		add(titleField, "growx");
		add(GUIHelper.labelFor(I18N.l("dialog.cultural_norm.rule_type"), ruleTypeCombo));
		add(ruleTypeCombo, "growx");
		add(GUIHelper.labelFor(I18N.l("dialog.place"), placeField));
		add(placeField, "growx");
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
	}

	private void setupListeners(){
		ruleTypeCombo.addActionListener(e -> fireChanged());
		calendarFromCombo.addActionListener(e -> fireChanged());
		calendarToCombo.addActionListener(e -> fireChanged());

		final DocumentListener docListener = new DocumentChangeListener(this::fireChanged);

		titleField.getDocument()
			.addDocumentListener(docListener);
		placeField.getDocument()
			.addDocumentListener(docListener);
		dateFromField.getDocument()
			.addDocumentListener(docListener);
		dateToField.getDocument()
			.addDocumentListener(docListener);

		//the calendar has a meaning only for a date that is written
		DateFieldMessage.enableCalendarWithDate(calendarFromCombo, () -> !dateFromField.getText().isBlank(), dateFromField);
		DateFieldMessage.enableCalendarWithDate(calendarToCombo, () -> !dateToField.getText().isBlank(), dateToField);
	}

	private void fireChanged(){
		if(onChanged != null)
			onChanged.accept(null);
	}

	@Override
	public Map<String, String> getFilters(){
		final Map<String, String> filters = new HashMap<>();
		filters.put(CulturalNormReader.TAG_TITLE, getTitle());
		filters.put(CulturalNormReader.TAG_TYPE, getRuleType());
		filters.put(CulturalNormReader.TAG_PLACE, getPlace());
		filters.put(CulturalNormReader.TAG_VALID_FROM, getValidFrom());
		filters.put(CulturalNormSearchStrategy.KEY_CALENDAR_FROM, getCalendarFrom());
		filters.put(CulturalNormReader.TAG_VALID_TO, getValidTo());
		filters.put(CulturalNormSearchStrategy.KEY_CALENDAR_TO, getCalendarTo());
		return filters;
	}

	public String getTitle(){
		return titleField.getText()
			.trim();
	}

	public String getRuleType(){
		return (ruleTypeCombo.getSelectedIndex() == 0? null: (String)ruleTypeCombo.getSelectedItem());
	}

	public String getPlace(){
		return placeField.getText()
			.trim();
	}

	public String getValidFrom(){
		return dateFromField.getText()
			.trim();
	}

	public String getCalendarFrom(){
		return (String)calendarFromCombo.getSelectedItem();
	}

	public String getValidTo(){
		return dateToField.getText()
			.trim();
	}

	public String getCalendarTo(){
		return (String)calendarToCombo.getSelectedItem();
	}

}
