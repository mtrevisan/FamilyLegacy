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
package io.github.mtrevisan.familylegacy.ui.components;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.readers.PrivacyReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.ui.bindings.BindingManager;
import io.github.mtrevisan.familylegacy.ui.bindings.BoundComboBox;
import io.github.mtrevisan.familylegacy.ui.bindings.BoundTextField;
import io.github.mtrevisan.familylegacy.ui.helpers.DatePicker;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import org.apache.commons.lang3.StringUtils;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import java.awt.Component;


/**
 * Panel for editing a {@code RESTRICTION_STRUCTURE} according to FLEF 0.2.0.
 * <p>
 * Structure:
 * <pre>
 * struct RestrictionStructure {
 *   level: enum {
 *     public,
 *     restricted,
 *     confidential
 *   }
 *   reason?: enum { living_person, privacy_law, copyright, repository_license, sensitive_information } | Text
 *   expires?: Date
 * }
 * </pre>
 */
public class PrivacyPanel extends JPanel{

	private final BindingManager bindingManager = new BindingManager();

	private final BoundComboBox<String> levelCombo;
	private final BoundComboBox<String> reasonCombo;
	private final BoundTextField expiresField;


	/**
	 * Constructs a new RestrictionPanel.
	 */
	public PrivacyPanel(final String path){
		levelCombo = new BoundComboBox<>(FLEFRecordHelper.composePath(path, PrivacyReader.TAG_LEVEL), GUIHelper.fillCombo(PrivacyReader.LEVELS, null));
		levelCombo.setI18NPrefix("enum.privacy.level");
		reasonCombo = new BoundComboBox<>(FLEFRecordHelper.composePath(path, PrivacyReader.TAG_REASON), GUIHelper.fillCombo(PrivacyReader.REASONS, null));
		reasonCombo.setI18NPrefix("enum.privacy.reason");
		reasonCombo.setEditable(true);
		expiresField = new BoundTextField(FLEFRecordHelper.composePath(path, PrivacyReader.TAG_EXPIRES));


		initComponents();
	}


	private void initComponents(){
		bindingManager.bind(levelCombo);
		bindingManager.bind(reasonCombo);
		bindingManager.bind(expiresField);



		setLayout(GUIHelper.createLabelFieldLayout(10, "[]10[]10[]"));

		// level
		GUIHelper.addLabeledComponent(this, I18N.l("dialog.privacy.level"), levelCombo);

		// reason
		GUIHelper.addLabeledComponent(this, I18N.l("dialog.privacy.reason"), reasonCombo);

		// expires
		GUIHelper.addLabeledComponent(this, I18N.l("dialog.privacy.expires"), DatePicker.withDateTimePicker(expiresField));
	}


	/**
	 * Loads data from a RESTRICTION record into the panel.
	 *
	 * @param record	the RESTRICTION record, or {@code null}
	 */
	public void load(final FLEFRecord record){
		clear();

		if(record == null || record.isEmpty())
			return;

		bindingManager.load(record);
	}


	/**
	 * Saves the panel data into a RESTRICTION record.
	 *
	 * @param record	an existing RESTRICTION record to update, or {@code null} to create a new one
	 */
	public void save(final FLEFRecord record){
		if(validateData())
			bindingManager.save(record);
	}


	/**
	 * Checks whether the panel has any data (i.e., LEVEL is selected).
	 *
	 * @return {@code true} if LEVEL is selected, otherwise {@code false}
	 */
	public boolean hasData(){
		final String level = (String)levelCombo.getSelectedItem();
		return StringUtils.isNotEmpty(level);
	}

	/**
	 * Validates the format of the EXPIRES date: empty, or a date and time with the offset from UTC (the protocol type {@code DateTime}).
	 */
	public boolean validateData(){
		final String level = StringUtils.trimToNull((String)levelCombo.getSelectedItem());
		final String reason = StringUtils.trimToNull(getReason());
		final String expires = StringUtils.trimToNull(expiresField.getText());

		//the level is required by the protocol: a reason or an expiration date alone make an invalid structure
		if(lacksLevel(level, reason, expires)){
			showError(I18N.tf("validation.privacy.level_required", I18N.t("dialog.privacy.level")), levelCombo);
			return false;
		}

		if(!DatePicker.isDateTime(expiresField.getText())){
			showError(I18N.tf("validation.date_time", I18N.t("dialog.privacy.expires")), expiresField);
			return false;
		}

		//the reason SHOULD be omitted when the level is public
		if(reason != null && PrivacyReader.ENUM_LEVEL_PUBLIC.equals(level))
			reasonCombo.setSelectedIndex(0);

		return true;
	}

	/** @return	Whether a reason or an expiration date is given without the level, which the protocol requires. */
	static boolean lacksLevel(final String level, final String reason, final String expires){
		return (StringUtils.isBlank(level) && (StringUtils.isNotBlank(reason) || StringUtils.isNotBlank(expires)));
	}

	private String getReason(){
		final Object reason = reasonCombo.getSelectedItem();
		return (reason != null? reason.toString(): null);
	}

	private void showError(final String message, final JComponent focus){
		//the field may be on a tab that is not the one shown
		final JTabbedPane tabs = (JTabbedPane)SwingUtilities.getAncestorOfClass(JTabbedPane.class, this);
		if(tabs != null){
			Component tab = this;
			while(tab != null && tab.getParent() != tabs)
				tab = tab.getParent();
			if(tab != null)
				tabs.setSelectedComponent(tab);
		}
		GUIHelper.showValidationErrorAndFocus(this, message, null, null, focus);
	}


	/**
	 * Clears all fields (sets LEVEL to empty, clears REASON and EXPIRES).
	 */
	public void clear(){
		levelCombo.setSelectedIndex(0);
		reasonCombo.setSelectedIndex(0);
		expiresField.setText(StringUtils.EMPTY);
	}

}
