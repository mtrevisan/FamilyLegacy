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
import io.github.mtrevisan.familylegacy.io.model.readers.NoteReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.ui.bindings.BoundComboBox;
import io.github.mtrevisan.familylegacy.ui.bindings.BoundFilteredComboBox;
import io.github.mtrevisan.familylegacy.ui.bindings.BoundTextArea;
import io.github.mtrevisan.familylegacy.ui.bindings.BoundTextField;
import io.github.mtrevisan.familylegacy.ui.components.fields.FlefLinkAssistant;
import io.github.mtrevisan.familylegacy.ui.components.fields.NoteCitationSources;
import io.github.mtrevisan.familylegacy.ui.components.fields.TimecodePlayback;
import io.github.mtrevisan.familylegacy.ui.components.lists.TranslationListPanel;
import io.github.mtrevisan.familylegacy.ui.components.markdown.MarkdownEditorPanel;
import io.github.mtrevisan.familylegacy.ui.components.markdown.MimeMismatch;
import io.github.mtrevisan.familylegacy.ui.dialogs.BaseRecordDialog;
import io.github.mtrevisan.familylegacy.ui.dialogs.PanelKey;
import io.github.mtrevisan.familylegacy.ui.dialogs.RecordDialogBuilder;
import io.github.mtrevisan.familylegacy.ui.handlers.NoteHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import io.github.mtrevisan.familylegacy.util.LocaleHelper;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import java.awt.Component;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;


/**
 * Dialog for editing a {@code NOTE_STRUCTURE} according to FLEF 0.2.0.
 * <p>
 * Structure:
 * <pre>
 * struct NoteStructure {
 *   title?: Text
 *   kind?: enum | Text
 *   text: Text
 *   mime?: Text
 *   locale?: LocaleCode
 *   translation*: struct {
 *     text: Text
 *     locale?: LocaleCode
 *   }
 *   source*: SourceCitation
 *   privacy?: PrivacyStructure
 *   audit: AuditStructure
 * }
 * </pre>
 * <p>
 * Tabs:
 * Tab 1 (Properties): title, kind, value, mime, locale, translation
 * Tab 7 (Sources): source
 * Tab 9 (Privacy): privacy
 * Tab 10 (Audit): audit
 */
public class NoteStructureDialog extends BaseRecordDialog{

	/** The media types of a note: the three the protocol has, in the combo of the editor (no empty choice: a note with none is plain text). */
	private static final String[] MIME_TYPES = NoteReader.MIME_TYPES.toArray(String[]::new);


	private final JPanel propertiesPanel;

	private final BoundTextField titleField;
	private final BoundComboBox<String> kindCombo;
	private final BoundTextArea textArea;
	private final MarkdownEditorPanel textEditor;
	private final BoundComboBox<String> mimeCombo;
	private final BoundFilteredComboBox<String> localeCombo;
	private final TranslationListPanel translationPanel;
	private final JButton moreButton = new JButton(I18N.t("dialog.note.more"));
	/** The tabs behind More..., in their order. */
	private final List<HiddenTab> hiddenTabs = new ArrayList<>();


	public static NoteStructureDialog createNew(final Window parent, final FLEFModel model){
		return createNew(parent, model, NoteStructureDialog::new);
	}

	public static NoteStructureDialog createEdit(final Window parent, final FLEFModel model, final FLEFRecord record){
		return createEdit(parent, model, record, NoteStructureDialog::new);
	}


	private NoteStructureDialog(final Window parent, final FLEFModel model, final FLEFRecord record){
		super(parent, model, record, NoteHandler.getInstance());

		propertiesPanel = GUIHelper.createLabelFieldPanel(10, "[]5[]10[]5[]5[]10[]");

		titleField = new BoundTextField(NoteReader.TAG_TITLE);
		kindCombo = new BoundComboBox<>(NoteReader.TAG_KIND, GUIHelper.fillCombo(NoteReader.KINDS, null));
		kindCombo.setI18NPrefix("enum.note.kind");
		kindCombo.setToolTipText(I18N.t("dialog.note.kind.tooltip"));
		textArea = new BoundTextArea(NoteReader.TAG_TEXT, 10, 40);
		textArea.setToolTipText(I18N.t("dialog.note.text.tooltip"));
		//typing flef: offers to choose the record to link (or the confidential marker)
		final FlefLinkAssistant linkAssistant = FlefLinkAssistant.install(textArea, this, model);
		textEditor = new MarkdownEditorPanel(textArea, linkAssistant::offer, new NoteCitationSources(this, model));
		//a time of a recording ([00:12:30]) opens the audio or video linked in the text at that time
		textEditor.setTimecodePlayer(new TimecodePlayback(this, model, null, textArea::getText));
		mimeCombo = new BoundComboBox<>(NoteReader.TAG_MIME, MIME_TYPES){
			@Override
			public void setText(final String value){
				//(a note with no media type is plain text, and one of a type that is not one of the three, or that was written as it was once, is the one it means)
				super.setText(NoteReader.normalizeMime(value));
			}
		};
		mimeCombo.setI18NPrefix("enum.note.mime_type");
		localeCombo = new BoundFilteredComboBox<>(NoteReader.TAG_LOCALE, GUIHelper.fillCombo(LocaleHelper.getAvailableLanguageTags().toArray(String[]::new), null));
		translationPanel = new TranslationListPanel(NoteReader.TAG_TRANSLATION, this, I18N.t("dialog.note.translations"), model);

		// Build common panels using the builder
		components = new RecordDialogBuilder(this, model, this.record)
			.withComponent(PanelKey.SOURCE, NoteReader.TAG_SOURCE, I18N.t("dialog.component.sources_with_citations"))
			.withComponent(PanelKey.PRIVACY, NoteReader.TAG_PRIVACY, null)
			.withComponent(PanelKey.AUDIT, NoteReader.TAG_AUDIT, null)
			.build();

		components.bind(titleField);
		components.bind(kindCombo);
		components.bind(textArea);
		components.bind(mimeCombo);
		components.bind(localeCombo);

		//a new note is written in Markdown (as the editor says, and as the reports need to know to format a story)
		if(isNew)
			mimeCombo.setSelectedItem(NoteReader.MIME_MARKDOWN);

		// Set up the image carousel selection listener on the source list
		setupSourceListSelection();

		finalizeDialog(parent);
	}


	@Override
	public void presetNoteKind(final String kind){
		kindCombo.setSelectedItem(kind);
		//the kind is already decided (the note was created from the list of the stories, or of the research notes): the editor stays as it is,
		//except for the title of a story
		showMore(hiddenTabs.isEmpty());
	}

	private boolean isStory(){
		return NoteReader.ENUM_KIND_STORY.equals(kindCombo.getText());
	}

	@Override
	protected JPanel createPropertiesPanel(){
		// title
		GUIHelper.addLabeledComponent(propertiesPanel, I18N.l("dialog.note.title"), titleField);

		// kind
		GUIHelper.addLabeledComponent(propertiesPanel, I18N.l("dialog.note.kind"), kindCombo);

		// text
		GUIHelper.addLabeledComponent(propertiesPanel, GUIHelper.requiredLabel("dialog.note.text"), textEditor);

		// mime
		GUIHelper.addLabeledComponent(propertiesPanel, I18N.l("dialog.note.mime_type"), mimeCombo);

		// locale
		GUIHelper.addLabeledComponent(propertiesPanel, I18N.l("dialog.note.locale"), localeCombo);

		// translation
		GUIHelper.addComponent(propertiesPanel, translationPanel);

		//a note is mostly a paragraph: all the rest (and the tabs) is behind More...
		moreButton.setToolTipText(I18N.t("dialog.note.more.tooltip"));
		moreButton.addActionListener(e -> {
			showMore(true);
			titleField.requestFocusInWindow();
		});
		propertiesPanel.add(moreButton, "skip 1,align leading");

		return propertiesPanel;
	}

	/** Whether the note has anything beyond its text (a collapsed editor would hide it). */
	private boolean hasMore(){
		//a story has its title in sight, and its kind is the one of the list it was opened from
		final boolean story = isStory();
		for(final String tag : new String[]{NoteReader.TAG_TITLE, NoteReader.TAG_KIND, NoteReader.TAG_MIME, NoteReader.TAG_LOCALE,
				NoteReader.TAG_TRANSLATION, NoteReader.TAG_SOURCE, NoteReader.TAG_PRIVACY})
			if(!(story && (NoteReader.TAG_TITLE.equals(tag) || NoteReader.TAG_KIND.equals(tag))) && findChild(tag) != null
					//(Markdown is what a note is, not something more)
					//(plain text and Markdown are what a note is, not something more)
					&& !(NoteReader.TAG_MIME.equals(tag) && !NoteReader.MIME_HTML.equals(NoteReader.normalizeMime(FLEFRecordHelper.getChildValue(record, tag)))))
				return true;
		return false;
	}

	/** Shows the details of the note and its tabs (and takes away the button that shows them), or hides them. */
	private void showMore(final boolean visible){
		for(final JComponent field : new JComponent[]{titleField, kindCombo, mimeCombo, localeCombo}){
			final boolean shown = (visible || field == titleField && isStory());
			final JLabel label = GUIHelper.getLabeledComponent(field);
			if(label != null)
				label.setVisible(shown);
			field.setVisible(shown);
		}
		translationPanel.setVisible(visible);
		moreButton.setVisible(!visible);

		if(!visible && hiddenTabs.isEmpty()){
			//the first tab (the properties) stays
			while(tabbedPane.getTabCount() > 1){
				final int index = tabbedPane.getTabCount() - 1;
				hiddenTabs.addFirst(new HiddenTab(tabbedPane.getTitleAt(index), tabbedPane.getToolTipTextAt(index),
					tabbedPane.getComponentAt(index)));
				tabbedPane.removeTabAt(index);
			}
		}
		else if(visible){
			for(final HiddenTab tab : hiddenTabs){
				tabbedPane.addTab(tab.title(), tab.content());
				tabbedPane.setToolTipTextAt(tabbedPane.getTabCount() - 1, tab.tooltip());
			}
			hiddenTabs.clear();
		}

		propertiesPanel.revalidate();
		propertiesPanel.repaint();
		if(isDisplayable())
			pack();
	}

	@Override
	public boolean showSelectedTab(final String tabName){
		showMoreFor(tabName);
		return super.showSelectedTab(tabName);
	}

	@Override
	public boolean showSelectedTabAndComponent(final String tabName, final PanelKey componentKey){
		showMoreFor(tabName);
		return super.showSelectedTabAndComponent(tabName, componentKey);
	}

	@Override
	public void showEntry(final String tabName, final FLEFRecord nested){
		showMoreFor(tabName);
		super.showEntry(tabName, nested);
	}

	@Override
	public void goToEntry(final String tabName, final FLEFRecord nested){
		showMoreFor(tabName);
		super.goToEntry(tabName, nested);
	}

	/** A tab that is not the properties one is behind More...: it is shown when something asks for it. */
	private void showMoreFor(final String tabName){
		if(tabName != null && !TAB_NAME_PROPERTIES.equals(tabName) && !hiddenTabs.isEmpty())
			showMore(true);
	}

	private record HiddenTab(String title, String tooltip, Component content){}

	@Override
	protected JPanel createSourcesPanel(){
		final JPanel panel = GUIHelper.createLabelFieldPanel(10, "[]");

		final JPanel sourcePanel = components.getPanel(PanelKey.SOURCE);
		GUIHelper.addComponent(panel, sourcePanel);

		// Image carousel below the source list
		// It will be hidden if no images are found
		GUIHelper.addComponent(panel, imageCarouselPanel);

		return panel;
	}

	@Override
	protected JPanel createPrivacyPanel(){
		return components.getPanel(PanelKey.PRIVACY);
	}

	@Override
	protected JPanel createAuditPanel(){
		return components.getPanel(PanelKey.AUDIT);
	}


	@Override
	protected void loadData(){
		components.load(record);

		translationPanel.load(record);

		//only the text is in sight, unless the note has something more
		showMore(hasMore());


		// Initially, update carousel based on the first selected source (if any)
		updateCarouselFromSelectedSource();
	}

	@Override
	protected boolean validData(){
		if(textArea.isEmpty()){
			GUIHelper.showValidationErrorAndFocus(this,
				I18N.tf("validation.required", I18N.t("dialog.note.text")),
				tabbedPane, propertiesPanel, textEditor);

			return false;
		}

		//a text that is HTML (or Markdown) and a type that says the other: ask, the reports would show it as written
		final MimeMismatch.Kind mismatch = MimeMismatch.check(NoteReader.normalizeMime(mimeCombo.getText()), textArea.getText());
		if(mismatch != MimeMismatch.Kind.NONE
				&& MessageDialogs.confirm(this, I18N.t("dialog.note.mime.mismatch." + mismatch.name().toLowerCase(Locale.ROOT)),
				I18N.t("validation.title"), JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION){
			if(hasMoreHidden())
				showMore(true);
			mimeCombo.requestFocusInWindow();
			return false;
		}

		return true;
	}

	/** @return	whether the details of the note (where the media type is) are behind More.... */
	private boolean hasMoreHidden(){
		return moreButton.isVisible();
	}

	@Override
	protected void saveData(){
		components.save(record);

		translationPanel.save(record);
	}


	static void main(final String[] args){
		GUIHelper.launch(NoteStructureDialog::createNew);
	}

}
