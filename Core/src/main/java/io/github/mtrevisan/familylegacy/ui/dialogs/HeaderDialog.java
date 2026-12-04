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
package io.github.mtrevisan.familylegacy.ui.dialogs;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.HeaderReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.ui.bindings.BoundTextArea;
import io.github.mtrevisan.familylegacy.ui.bindings.BoundTextField;
import io.github.mtrevisan.familylegacy.ui.components.lists.EntityListPanel;
import io.github.mtrevisan.familylegacy.ui.handlers.ContactHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.HeaderHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.ProjectInfo;
import io.github.mtrevisan.familylegacy.util.SoftwareInfo;

import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Window;
import java.io.IOException;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;


/**
 * Dialog for editing the {@code HEADER} singleton structure according to FLEF 0.2.0.
 * <p>
 * Structure:
 * <pre>
 * struct Header {
 *   protocol: struct {
 *     name: Text
 *     version: SemVer
 *   }
 *   source?: struct {
 *     name?: Text
 *     version?: SemVer
 *     organization?: Text
 *   }
 *   date: Date
 *   copyright?: Text
 *   submitter?: struct {
 *     contact*: ContactStructure
 *     remark?: Text
 *   }
 *   scope?: Text
 * }
 * </pre>
 * <p>
 * Tabs:
 * Tab 1 (Properties): (date), copyright, scope
 * Tab 11 (Submitter): name, contact, note
 */
public class HeaderDialog extends BaseRecordDialog{

	private static final String PROTOCOL_NAME = "Family LEgacy Format";
	private static final String PROTOCOL_VERSION = "0.2.0";

	private final BoundTextField protocolNameField;
	private final BoundTextField protocolVersionField;

	private final BoundTextField sourceNameField;
	private final BoundTextField sourceVersionField;
	private final BoundTextField sourceOrganizationField;

	private final BoundTextField dateField;

	private final BoundTextArea copyrightArea;

	private final EntityListPanel submitterContactListPanel;
	private final BoundTextArea submitterRemarkArea;

	private final BoundTextArea scopeArea;


	public HeaderDialog(final Window parent, final FLEFModel model, final FLEFRecord record){
		super(parent, model, model.getHeader(), HeaderHandler.getInstance());

		final String sourceName = ProjectInfo.getAppName();
		final String sourceVersion = ProjectInfo.getAppVersion();

		protocolNameField = new BoundTextField(HeaderReader.TAG_PROTOCOL_NAME, PROTOCOL_NAME);
		protocolVersionField = new BoundTextField(HeaderReader.TAG_PROTOCOL_VERSION, PROTOCOL_VERSION);
		sourceNameField = new BoundTextField(HeaderReader.TAG_SOURCE_NAME, sourceName);
		sourceVersionField = new BoundTextField(HeaderReader.TAG_SOURCE_VERSION, sourceVersion);
		sourceOrganizationField = new BoundTextField(HeaderReader.TAG_SOURCE_ORGANIZATION, SoftwareInfo.ORGANIZATION);
		dateField = new BoundTextField(HeaderReader.TAG_DATE);
		dateField.setEnabled(false);
		copyrightArea = new BoundTextArea(HeaderReader.TAG_COPYRIGHT, 3, 25);
		submitterContactListPanel = EntityListPanel.createForStructure(HeaderReader.TAG_SUBMITTER_CONTACT, this, I18N.t("dialog.header.contacts"), model, ContactHandler.class);
		submitterRemarkArea = new BoundTextArea(HeaderReader.TAG_SUBMITTER_REMARK, 3, 25);
		scopeArea = new BoundTextArea(HeaderReader.TAG_SCOPE, 3, 25);

		// Build common panels using the builder
		components = new RecordDialogBuilder(this, model, this.record)
			.build();

		components.bind(protocolNameField);
		components.bind(protocolVersionField);
		components.bind(sourceNameField);
		components.bind(sourceVersionField);
		components.bind(sourceOrganizationField);
		components.bind(dateField);
		components.bind(copyrightArea);
		components.bind(submitterRemarkArea);
		components.bind(scopeArea);


		finalizeDialog(parent);
	}


	@Override
	protected void initComponents(){
		setLayout(GUIHelper.createLabelFieldLayout(10, "[grow]"));

		addTabIfNotNull(tabbedPane, TAB_NAME_PROPERTIES, createPropertiesPanel());
		addTabIfNotNull(tabbedPane, TAB_NAME_SUBMITTER, createSubmitterPanel());
		GUIHelper.addComponent(this, tabbedPane);

		final JPanel buttonPanel = GUIHelper.createButtonPanel(this,
			this::save,
			this::cancel);
		add(buttonPanel, BorderLayout.SOUTH);
	}


	@Override
	protected JPanel createPropertiesPanel(){
		final JPanel panel = GUIHelper.createLabelFieldPanel(10, "[]10[]10[]");

		// date
		GUIHelper.addLabeledComponent(panel, I18N.l("dialog.header.date"), dateField);

		// copyright
		GUIHelper.addLabeledComponent(panel, I18N.l("dialog.header.copyright"), copyrightArea);

		// scope
		GUIHelper.addLabeledComponent(panel, I18N.l("dialog.header.scope"), scopeArea);

		return panel;
	}

	private JPanel createSubmitterPanel(){
		final JPanel panel = GUIHelper.createLabelFieldPanel(10, "[]10[]");

		// contact
		GUIHelper.addComponent(panel, submitterContactListPanel);

		// note
		GUIHelper.addLabeledComponent(panel, I18N.l("dialog.header.remark"), submitterRemarkArea);

		return panel;
	}


	@Override
	protected void loadData(){
		components.load(record);

		//the date is written by the application when the file is saved: it is shown (read-only) only if the file already has one
		GUIHelper.setComponentVisible(dateField, !dateField.isEmpty());
		dateField.setEnabled(false);

		submitterContactListPanel.load(record);
	}

	@Override
	protected void saveData(){
		if(dateField.isEmpty())
			dateField.setText(DateTimeFormatter.ISO_INSTANT.format(Instant.now().truncatedTo(ChronoUnit.SECONDS)));

		components.save(record);

		submitterContactListPanel.save(record);
	}


	static void main(final String[] args) throws IOException{
		GUIHelper.launch(HeaderDialog::new, "/tests/test.flef", null);
	}

}
