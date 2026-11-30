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
package io.github.mtrevisan.familylegacy.ui.aiassistant;

import io.github.mtrevisan.familylegacy.externalcontext.ChatException;
import io.github.mtrevisan.familylegacy.externalcontext.ChatLink;
import io.github.mtrevisan.familylegacy.externalcontext.ChatProviderInfo;
import io.github.mtrevisan.familylegacy.externalcontext.ChatReply;
import io.github.mtrevisan.familylegacy.externalcontext.ChatSession;
import io.github.mtrevisan.familylegacy.externalcontext.ChatSettings;
import io.github.mtrevisan.familylegacy.externalcontext.ChatStep;
import io.github.mtrevisan.familylegacy.externalcontext.ChatUsage;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.RecordAddress;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.util.MiniJson;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.event.HyperlinkEvent;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;


/**
 * "Ask AI": a window, that stays open next to the work, to ask questions about the file and read the answers. The model reads the file through
 * the same tools and the same privacy rules as the programs that connect to the server; what a search finds comes from the file (with links
 * that open the records), and every address in an answer is checked. It changes nothing: what it suggests goes to the inbox of the proposals.
 * <p>
 * It closes with ESC. It is there only if the plugin of the assistant is installed.
 */
public final class AskAiDialog extends JDialog{

	private static final Logger LOGGER = LoggerFactory.getLogger(AskAiDialog.class);

	private static final String HEAD = "<html><body style=\"font-family:SansSerif;font-size:12pt\">";
	private static final String TAIL = "</body></html>";

	/** The window that is open (there is one at a time). */
	private static AskAiDialog open;


	private final transient AiAssistantController controller;
	private final transient FLEFModel liveModel;
	private final String individualId;
	private final transient Consumer<String> recordOpener;

	private final JComboBox<ChatProviderInfo> providerBox = new JComboBox<>();
	private final JTextField modelField = new JTextField(18);
	private final JTextField endpointField = new JTextField(30);
	private final JPasswordField keyField = new JPasswordField(24);
	private final JCheckBox rememberBox = new JCheckBox(I18N.t("ai_assistant.remember_key"));
	private final JCheckBox freeTextBox = new JCheckBox(I18N.t("ai_assistant.free_text"));
	private final JLabel noteLabel = new JLabel();
	private final JEditorPane transcript = new JEditorPane("text/html", StringUtils.EMPTY);
	private final JTextField inputField = new JTextField();
	private final JButton sendButton = new JButton(I18N.t("ai_assistant.send"));
	private final JButton whatButton = new JButton(I18N.t("ai_assistant.what_is_sent"));
	private final JButton newButton = new JButton(I18N.t("ai_assistant.new_conversation"));
	private final JLabel status = new JLabel(" ");
	private final JTextArea queryArea = new JTextArea(3, 40);
	private final JButton queryButton = new JButton(I18N.t("ai_assistant.run_again"));
	private final JPanel queryPanel = new JPanel(new BorderLayout(6, 4));

	private final StringBuilder body = new StringBuilder();
	private transient ChatSession session;
	private transient ChatSettings sessionSettings;
	private boolean busy;
	private boolean hinted;


	/**
	 * Opens the window, or brings forward the one that is open.
	 *
	 * @param owner	The window it belongs to.
	 * @param model	The file (the records that a link opens are the ones of this).
	 * @param individualId	The individual the user is looking at, {@code null} if none: the questions say so.
	 * @param recordOpener	Opens the editor of a record (what a link of the conversation does).
	 */
	public static void open(final Window owner, final FLEFModel model, final String individualId, final Consumer<String> recordOpener){
		final AiAssistantController controller = AiAssistantController.shared();
		if(!controller.isAvailable())
			return;

		if(open != null && open.isDisplayable()){
			open.toFront();
			open.inputField.requestFocusInWindow();
			return;
		}

		open = new AskAiDialog(owner, model, individualId, controller, recordOpener);
		open.setVisible(true);
	}

	AskAiDialog(final Window owner, final FLEFModel model, final String individualId, final AiAssistantController controller,
			final Consumer<String> recordOpener){
		super(owner, I18N.t("ai_assistant.title"), ModalityType.MODELESS);

		this.controller = controller;
		liveModel = model;
		this.individualId = individualId;
		this.recordOpener = recordOpener;

		buildContent();
		GUIHelper.installEscapeToClose(this);
		addWindowListener(new WindowAdapter(){
			@Override
			public void windowClosed(final WindowEvent e){
				if(session != null)
					session.cancel();
				if(open == AskAiDialog.this)
					open = null;
			}
		});

		for(final ChatProviderInfo provider : controller.providers())
			providerBox.addItem(provider);
		final ChatProviderInfo last = controller.lastProvider();
		if(last != null)
			providerBox.setSelectedItem(last);
		loadSettings();
		providerBox.addActionListener(e -> loadSettings());
		append("<i>" + TranscriptHtml.escape(individualId != null && liveModel != null
			? I18N.tf("ai_assistant.looking_at", RecordAddress.of(liveModel.getRecordById(individualId)).uri()): I18N.t("ai_assistant.welcome")) + "</i><br>");

		pack();
		setSize(Math.max(getWidth(), 760), 640);
		setLocationRelativeTo(owner);
	}


	/* ======================================================================
	 *                          Layout
	 * ====================================================================== */

	private void buildContent(){
		final JPanel settings = new JPanel(new GridBagLayout());
		settings.setBorder(BorderFactory.createEmptyBorder(8, 8, 4, 8));
		final GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(2, 4, 2, 4);
		c.anchor = GridBagConstraints.WEST;
		c.fill = GridBagConstraints.HORIZONTAL;

		c.gridx = 0;
		c.gridy = 0;
		settings.add(new JLabel(I18N.t("ai_assistant.provider")), c);
		c.gridx = 1;
		settings.add(providerBox, c);
		c.gridx = 2;
		settings.add(new JLabel(I18N.t("ai_assistant.model")), c);
		c.gridx = 3;
		settings.add(modelField, c);

		c.gridx = 0;
		c.gridy = 1;
		settings.add(new JLabel(I18N.t("ai_assistant.address")), c);
		c.gridx = 1;
		c.gridwidth = 3;
		settings.add(endpointField, c);

		c.gridx = 0;
		c.gridy = 2;
		c.gridwidth = 1;
		settings.add(new JLabel(I18N.t("ai_assistant.key")), c);
		c.gridx = 1;
		settings.add(keyField, c);
		c.gridx = 2;
		c.gridwidth = 2;
		rememberBox.setToolTipText(I18N.t("ai_assistant.remember_key.tooltip"));
		settings.add(rememberBox, c);

		c.gridx = 0;
		c.gridy = 3;
		c.gridwidth = 4;
		freeTextBox.setToolTipText(I18N.t("ai_assistant.free_text.tooltip"));
		settings.add(freeTextBox, c);
		c.gridy = 4;
		settings.add(noteLabel, c);

		transcript.setEditable(false);
		transcript.addHyperlinkListener(e -> {
			if(e.getEventType() == HyperlinkEvent.EventType.ACTIVATED)
				openRecord(e.getDescription());
		});
		final JScrollPane scroll = new JScrollPane(transcript);
		scroll.setPreferredSize(new Dimension(720, 300));

		queryArea.setLineWrap(true);
		queryPanel.setBorder(BorderFactory.createTitledBorder(I18N.t("ai_assistant.query")));
		queryPanel.add(new JScrollPane(queryArea), BorderLayout.CENTER);
		queryPanel.add(queryButton, BorderLayout.EAST);
		queryPanel.setVisible(false);
		queryButton.addActionListener(e -> runQueryAgain());

		final JPanel input = new JPanel(new BorderLayout(6, 0));
		input.add(inputField, BorderLayout.CENTER);
		final JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
		buttons.add(whatButton);
		buttons.add(newButton);
		buttons.add(sendButton);
		input.add(buttons, BorderLayout.EAST);
		inputField.addActionListener(e -> sendOrCancel());
		sendButton.addActionListener(e -> sendOrCancel());
		whatButton.addActionListener(e -> showWhatIsSent());
		newButton.addActionListener(e -> startOver());

		final JPanel south = new JPanel(new BorderLayout(0, 4));
		south.setBorder(BorderFactory.createEmptyBorder(4, 8, 8, 8));
		south.add(queryPanel, BorderLayout.NORTH);
		south.add(input, BorderLayout.CENTER);
		south.add(status, BorderLayout.SOUTH);

		getContentPane().setLayout(new BorderLayout());
		getContentPane().add(settings, BorderLayout.NORTH);
		getContentPane().add(scroll, BorderLayout.CENTER);
		getContentPane().add(south, BorderLayout.SOUTH);
	}

	private ChatProviderInfo provider(){
		return (ChatProviderInfo)providerBox.getSelectedItem();
	}

	private void loadSettings(){
		final ChatProviderInfo provider = provider();
		if(provider == null)
			return;

		final ChatSettings saved = controller.savedSettings(provider);
		modelField.setText(saved.model());
		endpointField.setText(saved.endpoint());
		keyField.setText(StringUtils.defaultString(saved.apiKey()));
		keyField.setEnabled(provider.needsKey());
		rememberBox.setEnabled(provider.needsKey() && controller.canKeepKey());
		rememberBox.setSelected(controller.keyRemembered(provider));
		freeTextBox.setEnabled(!provider.local());
		freeTextBox.setSelected(saved.allowFreeText());
		noteLabel.setText("<html>" + TranscriptHtml.escape((provider.local()? I18N.t("ai_assistant.local"): I18N.t("ai_assistant.cloud"))
			+ (provider.note().isEmpty()? StringUtils.EMPTY: " " + provider.note())) + "</html>");
		session = null;
	}

	private ChatSettings currentSettings(){
		final ChatProviderInfo provider = provider();
		final String key = new String(keyField.getPassword());
		return new ChatSettings(provider.id(), endpointField.getText().strip(), modelField.getText().strip(),
			(provider.needsKey() && !key.isBlank()? key.strip(): null), freeTextBox.isSelected() && !provider.local());
	}


	/* ======================================================================
	 *                          The conversation
	 * ====================================================================== */

	private void append(final String html){
		body.append(html);
		transcript.setText(HEAD + body + TAIL);
		SwingUtilities.invokeLater(() -> transcript.setCaretPosition(transcript.getDocument().getLength()));
	}

	private void setBusy(final boolean busy){
		this.busy = busy;
		sendButton.setText(busy? I18N.t("ai_assistant.cancel"): I18N.t("ai_assistant.send"));
		inputField.setEnabled(!busy);
		newButton.setEnabled(!busy);
		whatButton.setEnabled(!busy);
		providerBox.setEnabled(!busy);
		status.setText(busy? I18N.t("ai_assistant.thinking"): usageText());
	}

	private String usageText(){
		final ChatUsage usage = (session != null? session.usage(): ChatUsage.NONE);
		return (usage.requests() == 0? " ": I18N.tf("ai_assistant.usage", usage.requests(), usage.tokens()));
	}

	/** Opens the conversation if the settings changed, {@code false} (with the reason in the status) if it cannot. */
	private boolean ensureSession(){
		final ChatSettings settings = currentSettings();
		if(session != null && settings.equals(sessionSettings))
			return true;

		try{
			session = controller.open(settings);
			sessionSettings = settings;
			hinted = false;
			return true;
		}
		catch(final ChatException e){
			status.setText(e.getMessage());
			return false;
		}
	}

	private void sendOrCancel(){
		if(busy){
			if(session != null)
				session.cancel();
			return;
		}

		final String typed = inputField.getText().strip();
		if(typed.isEmpty() || !ensureSession())
			return;

		final ChatProviderInfo provider = provider();
		final String question = (individualId != null && !hinted && liveModel != null && liveModel.getRecordById(individualId) != null
			? I18N.tf("ai_assistant.looking_at_question", RecordAddress.of(liveModel.getRecordById(individualId)).uri()) + " " + typed: typed);
		if(!controller.hasSeenWhatIsSent(provider)){
			//before the first use of a provider the user sees exactly what leaves the computer
			final JTextArea preview = new JTextArea(session.preview(question), 18, 70);
			preview.setEditable(false);
			preview.setLineWrap(true);
			preview.setWrapStyleWord(true);
			final int answer = JOptionPane.showConfirmDialog(this, new JScrollPane(preview), I18N.tf("ai_assistant.preview.title", provider.name()),
				JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
			if(answer != JOptionPane.OK_OPTION)
				return;

			controller.markWhatIsSentSeen(provider);
		}

		inputField.setText(StringUtils.EMPTY);
		hinted = true;
		append("<p><b>" + TranscriptHtml.escape(I18N.t("ai_assistant.you")) + "</b> " + TranscriptHtml.escape(typed) + "</p>");
		setBusy(true);
		final ChatSession asking = session;
		final ChatSettings used = sessionSettings;
		CompletableFuture
			.supplyAsync(() -> {
				try{
					return asking.ask(question);
				}
				catch(final ChatException e){
					throw new IllegalStateException(e.getMessage(), e);
				}
			})
			.whenComplete((reply, error) -> SwingUtilities.invokeLater(() -> {
				setBusy(false);
				if(error != null)
					showFailure(error);
				else{
					showReply(reply);
					controller.remember(used, rememberBox.isSelected());
				}
			}));
	}

	private void showFailure(final Throwable error){
		final Throwable cause = (error.getCause() != null && error instanceof java.util.concurrent.CompletionException? error.getCause(): error);
		LOGGER.debug("The assistant could not answer", cause);
		append("<p style=\"color:#b00020\">" + TranscriptHtml.escape(StringUtils.defaultIfBlank(cause.getMessage(), cause.toString())) + "</p>");
	}

	private void showReply(final ChatReply reply){
		final StringBuilder html = new StringBuilder("<p><b>").append(TranscriptHtml.escape(I18N.t("ai_assistant.assistant"))).append("</b><br>");
		html.append(TranscriptHtml.answer(reply.text())).append("</p>");
		if(!reply.unresolved().isEmpty())
			html.append("<p style=\"color:#b00020\">&#9888; ")
				.append(TranscriptHtml.escape(I18N.tf("ai_assistant.unresolved", String.join(", ", reply.unresolved()))))
				.append("</p>");

		String lastQuery = null;
		for(final ChatStep step : reply.steps()){
			html.append("<small style=\"color:gray\">")
				.append(TranscriptHtml.escape(I18N.tf("ai_assistant.step", step.tool(), StringUtils.abbreviate(step.arguments(), 120))))
				.append(step.error()? " (" + TranscriptHtml.escape(I18N.t("ai_assistant.step.failed")) + ")": StringUtils.EMPTY)
				.append("</small><br>");
			if("search".equals(step.tool())){
				lastQuery = queryOf(step.arguments());
				html.append(linksOf(step.found()));
			}
		}
		append(html.toString());
		if(lastQuery != null){
			queryArea.setText(lastQuery);
			queryPanel.setVisible(true);
			revalidate();
		}
		status.setText(usageText());
	}

	/** @return	The links to the records that a search found, as the list of what the file says (not what the model says). */
	private static String linksOf(final List<ChatLink> found){
		if(found.isEmpty())
			return "<i>" + TranscriptHtml.escape(I18N.t("ai_assistant.found.none")) + "</i><br>";

		final StringBuilder html = new StringBuilder("<b>").append(TranscriptHtml.escape(I18N.t("ai_assistant.found"))).append("</b><br>");
		for(final ChatLink link : found)
			html.append("&nbsp;&nbsp;&bull; <a href=\"").append(TranscriptHtml.escape(link.address())).append("\">")
				.append(TranscriptHtml.escape(link.label())).append("</a><br>");
		return html.toString();
	}

	/** @return	The query a search step ran, as the text the user can edit: the structure, or the words if the model gave only those. */
	static String queryOf(final String arguments){
		try{
			final Map<String, Object> map = MiniJson.parseObject(arguments);
			if(map.get("query") instanceof Map<?, ?> query)
				return MiniJson.write(query);
			if(map.get("query") instanceof String query)
				return query;
			if(map.get("text") instanceof String words){
				final Map<String, Object> name = new LinkedHashMap<>();
				name.put("kind", "name");
				name.put("text", words);
				return MiniJson.write(name);
			}
		}
		catch(final IllegalArgumentException ignored){
			//the model wrote something that is not JSON: the user starts from nothing
		}
		return "{}";
	}

	private void runQueryAgain(){
		if(session == null)
			return;

		final String query = queryArea.getText();
		final ChatSession searching = session;
		queryButton.setEnabled(false);
		CompletableFuture
			.supplyAsync(() -> searching.search(query))
			.whenComplete((found, error) -> SwingUtilities.invokeLater(() -> {
				queryButton.setEnabled(true);
				if(error != null)
					showFailure(error);
				else
					append("<p><b>" + TranscriptHtml.escape(I18N.t("ai_assistant.search_again")) + "</b><br>" + linksOf(found) + "</p>");
			}));
	}

	private void showWhatIsSent(){
		if(!ensureSession())
			return;

		final JTextArea preview = new JTextArea(session.preview(inputField.getText().strip()), 18, 70);
		preview.setEditable(false);
		preview.setLineWrap(true);
		preview.setWrapStyleWord(true);
		JOptionPane.showMessageDialog(this, new JScrollPane(preview), I18N.tf("ai_assistant.preview.title", provider().name()),
			JOptionPane.INFORMATION_MESSAGE);
	}

	private void startOver(){
		if(session != null)
			session.reset();
		//a new conversation reads the file as it is now
		session = null;
		sessionSettings = null;
		body.setLength(0);
		queryPanel.setVisible(false);
		append("<i>" + TranscriptHtml.escape(I18N.t("ai_assistant.welcome")) + "</i><br>");
		status.setText(" ");
	}

	private void openRecord(final String address){
		if(liveModel == null)
			return;

		final RecordAddress parsed = RecordAddress.parse(address).orElse(null);
		if(parsed != null && parsed.exists(liveModel))
			recordOpener.accept(parsed.id());
		else
			status.setText(I18N.tf("assistant.go_to_record.missing", Objects.toString(address)));
	}

	/** @return	The text of the conversation (for the tests). */
	String transcriptText(){
		return transcript.getText();
	}

	/** Sends a question as if the user had written it (for the tests). */
	void ask(final String question){
		inputField.setText(question);
		sendOrCancel();
	}

	boolean isBusy(){
		return busy;
	}

	String statusText(){
		return status.getText();
	}

}
