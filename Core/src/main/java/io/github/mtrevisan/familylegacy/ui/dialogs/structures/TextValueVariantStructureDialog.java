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
package io.github.mtrevisan.familylegacy.ui.dialogs.structures;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.TextValueVariantReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.ui.bindings.BoundComboBox;
import io.github.mtrevisan.familylegacy.ui.bindings.BoundTextField;
import io.github.mtrevisan.familylegacy.ui.dialogs.BaseRecordDialog;
import io.github.mtrevisan.familylegacy.ui.dialogs.RecordDialogBuilder;
import io.github.mtrevisan.familylegacy.ui.handlers.TextValueVariantHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;

import javax.swing.ButtonGroup;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import java.awt.FlowLayout;
import java.awt.Window;


/**
 * Dialog for editing a {@code TEXT_VALUE_VARIANT} according to FLEF 0.2.0.
 * <p>
 * Structure:
 * <pre>
 * TextValueVariant = oneof {
 *   phonetic: struct {
 *     system: Text
 *     value: Text
 *   }
 *   transcription: struct {
 *     system: enum {
 *       romaji, hepburn, kunreishiki, nihonshiki,
 *       pinyin, wadegiles,
 *       bgn_pcgn,
 *       iso9,
 *       ala_lc,
 *       dmg,
 *       buckwalter,
 *       iso233,
 *       iso259,
 *       iast,
 *       iso15919, hunterian,
 *       mccune_reischauer, revised_korean,
 *       scientific
 *     } | Text
 *     type?: enum {
 *       romanized, latinized, anglicized, francized, germanized, italianized, hispanicized, lusitanized, cyrillized,
 *       arabized, hebraized, hellenized, gairaigized, kanaized, hangulized, modernized, normalized
 *     } | Text
 *     value: Text
 *   }
 * }
 * </pre>
 */
public class TextValueVariantStructureDialog extends BaseRecordDialog{

	private final JPanel propertiesPanel;

	private final JRadioButton phoneticRadio = new JRadioButton(I18N.t("dialog.name.variant.phonetic"), true);
	private final JRadioButton transcriptionRadio = new JRadioButton(I18N.t("dialog.name.variant.transcription"));
	private final BoundTextField phoneticSystemField;
	private final BoundComboBox<String> transcriptionSystemCombo;
	private final BoundComboBox<String> typeCombo;
	private final BoundTextField phoneticValueField;
	private final BoundTextField transcriptionValueField;


	public static TextValueVariantStructureDialog createNew(final Window parent, final FLEFModel model){
		return createNew(parent, model, TextValueVariantStructureDialog::new);
	}

	public static TextValueVariantStructureDialog createEdit(final Window parent, final FLEFModel model, final FLEFRecord record){
		return createEdit(parent, model, record, TextValueVariantStructureDialog::new);
	}


	private TextValueVariantStructureDialog(final Window parent, final FLEFModel model, final FLEFRecord record){
		super(parent, model, record, TextValueVariantHandler.getInstance());

		propertiesPanel = GUIHelper.createLabelFieldPanel(0, "[]15[]5[]5[]5[]");

		phoneticSystemField = new BoundTextField(TextValueVariantReader.TAG_PHONETIC_SYSTEM);
		phoneticSystemField.setToolTipText(I18N.t("dialog.name.variant.phonetic.system.tooltip"));
		transcriptionSystemCombo = new BoundComboBox<>(TextValueVariantReader.TAG_TRANSCRIPTION_SYSTEM, GUIHelper.fillCombo(TextValueVariantReader.TRANSCRIPTION_SYSTEMS, null));
		transcriptionSystemCombo.setI18NPrefix("enum.text_value_variant.transcription.system");
		transcriptionSystemCombo.setEditable(true);
		typeCombo = new BoundComboBox<>(TextValueVariantReader.TAG_TRANSCRIPTION_TYPE, GUIHelper.fillCombo(TextValueVariantReader.TRANSCRIPTION_TYPES, null));
		typeCombo.setI18NPrefix("enum.text_value_variant.transcript.type");
		typeCombo.setEditable(true);
		phoneticValueField = new BoundTextField(TextValueVariantReader.TAG_PHONETIC_VALUE);
		transcriptionValueField = new BoundTextField(TextValueVariantReader.TAG_TRANSCRIPTION_VALUE);

		// Build common panels using the builder
		components = new RecordDialogBuilder(this, model, this.record)
			.build();

		components.bind(phoneticSystemField);
		components.bind(transcriptionSystemCombo);
		components.bind(typeCombo);
		components.bind(phoneticValueField);
		components.bind(transcriptionValueField);


		finalizeDialog(parent);
	}


	@Override
	protected JPanel createPropertiesPanel(){
		final ButtonGroup group = new ButtonGroup();
		group.add(phoneticRadio);
		group.add(transcriptionRadio);

		final JPanel radioPanel = new JPanel(new FlowLayout(FlowLayout.LEADING));
		radioPanel.add(phoneticRadio);
		radioPanel.add(transcriptionRadio);

		GUIHelper.addLabeledComponent(propertiesPanel, I18N.l("dialog.name.variant.kind"), radioPanel);

		final JLabel phoneticsSystemLabel = new JLabel(GUIHelper.requiredLabel("dialog.name.variant.system"));
		phoneticsSystemLabel.setLabelFor(phoneticSystemField);
		propertiesPanel.add(phoneticsSystemLabel, "align label");
		propertiesPanel.add(phoneticSystemField, "growx,wrap");
		propertiesPanel.add(transcriptionSystemCombo, "growx,wrap");

		GUIHelper.addLabeledComponent(propertiesPanel, I18N.l("dialog.name.variant.type"), typeCombo);

		GUIHelper.addLabeledComponent(propertiesPanel, GUIHelper.requiredLabel("dialog.name.variant.phonetic.value"), phoneticValueField);
		GUIHelper.addLabeledComponent(propertiesPanel, GUIHelper.requiredLabel("dialog.name.variant.transcription.value"), transcriptionValueField);

		phoneticRadio.addActionListener(e -> updateFieldsState());
		transcriptionRadio.addActionListener(e -> updateFieldsState());

		updateFieldsState();

		return propertiesPanel;
	}


	@Override
	protected void loadData(){
		final FLEFRecord phonetic = record.getTheOnlyChild(TextValueVariantReader.TAG_PHONETIC);
		final FLEFRecord transcription = record.getTheOnlyChild(TextValueVariantReader.TAG_TRANSCRIPTION);

		components.load(record);

		if(phonetic != null)
			phoneticRadio.setSelected(true);
		else if(transcription != null)
			transcriptionRadio.setSelected(true);

		updateFieldsState();
	}

	private void updateFieldsState(){
		final boolean isPhonetic = phoneticRadio.isSelected();
		final boolean isTranscription = transcriptionRadio.isSelected();

		// Toggle visibility for System components
		phoneticSystemField.setVisible(isPhonetic);
		phoneticSystemField.setEnabled(isPhonetic);
		transcriptionSystemCombo.setVisible(isTranscription);
		transcriptionSystemCombo.setEnabled(isTranscription);

		// Toggle visibility for Type components
		GUIHelper.setComponentVisible(typeCombo, isTranscription);

		// only the value of the chosen kind is shown (and required)
		GUIHelper.setComponentVisible(phoneticValueField, isPhonetic);
		GUIHelper.setComponentVisible(transcriptionValueField, isTranscription);

		pack();
	}

	@Override
	protected boolean validData(){
		if(phoneticRadio.isSelected() && phoneticSystemField.isEmpty()){
			GUIHelper.showValidationErrorAndFocus(this,
				I18N.tf("validation.required", I18N.t("dialog.name.variant.system")),
				tabbedPane, propertiesPanel, phoneticSystemField);

			return false;
		}

		if(phoneticRadio.isSelected() && phoneticValueField.isEmpty()){
			GUIHelper.showValidationErrorAndFocus(this,
				I18N.tf("validation.required", I18N.t("dialog.name.variant.phonetic.value")),
				tabbedPane, propertiesPanel, phoneticValueField);

			return false;
		}

		if(transcriptionRadio.isSelected() && !transcriptionSystemCombo.isValued()){
			GUIHelper.showValidationErrorAndFocus(this,
				I18N.tf("validation.required", I18N.t("dialog.name.variant.system")),
				tabbedPane, propertiesPanel, transcriptionSystemCombo);

			return false;
		}

		if(transcriptionRadio.isSelected() && transcriptionValueField.isEmpty()){
			GUIHelper.showValidationErrorAndFocus(this,
				I18N.tf("validation.required", I18N.t("dialog.name.variant.transcription.value")),
				tabbedPane, propertiesPanel, transcriptionValueField);

			return false;
		}

		return true;
	}

	@Override
	public void saveData(){
		if(phoneticRadio.isSelected())
			record.setTag(TextValueVariantReader.TAG_PHONETIC);
		else if(transcriptionRadio.isSelected())
			record.setTag(TextValueVariantReader.TAG_TRANSCRIPTION);

		components.save(record);
	}


	static void main(final String[] args){
		GUIHelper.launch(TextValueVariantStructureDialog::createNew);
	}

}
