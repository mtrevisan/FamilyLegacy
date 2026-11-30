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
package io.github.mtrevisan.familylegacy.ui.aiaccess;

import io.github.mtrevisan.familylegacy.externalcontext.ContextFinding;
import io.github.mtrevisan.familylegacy.externalcontext.ContextKind;
import io.github.mtrevisan.familylegacy.externalcontext.ContextProvider;
import io.github.mtrevisan.familylegacy.externalcontext.ContextProviders;
import io.github.mtrevisan.familylegacy.externalcontext.ContextRequest;
import io.github.mtrevisan.familylegacy.externalcontext.ContextResult;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.datatransfer.StringSelection;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.StringJoiner;


/**
 * "Copy Context for AI": the context of an individual, of their family or of the research, curated and passed through the privacy rules,
 * to read here and copy to the chat of whatever AI the user uses. Nothing is sent anywhere: the user copies and pastes.
 * <p>
 * It exists only if a provider of context is installed (the plugin {@code ai-context.jar}). The destination decides what is left out: for a
 * service outside this computer the people who may be living are masked, what is restricted is left out, and the notes and the other
 * free text go only if the user ticks the box.
 * </p>
 */
public final class ContextForAiDialog extends JDialog{

	private static final Logger LOGGER = LoggerFactory.getLogger(ContextForAiDialog.class);

	private static final Integer[] BUDGETS = {2_000, 4_000, 6_000, 12_000, 30_000};


	/** What the user may ask for. */
	private enum Choice{

		PERSON(ContextKind.PERSON, true, "assistant.ai_context.kind.person"),
		FAMILY(ContextKind.FAMILY, true, "assistant.ai_context.kind.family"),
		RESEARCH_PERSON(ContextKind.RESEARCH, true, "assistant.ai_context.kind.research_person"),
		RESEARCH_FILE(ContextKind.RESEARCH, false, "assistant.ai_context.kind.research_file");


		private final ContextKind kind;
		private final boolean needsIndividual;
		private final String key;


		Choice(final ContextKind kind, final boolean needsIndividual, final String key){
			this.kind = kind;
			this.needsIndividual = needsIndividual;
			this.key = key;
		}


		@Override
		public String toString(){
			return I18N.t(key);
		}

	}


	private final FLEFModel model;
	private final ContextProvider provider;
	/** The individual the window is looking at, {@code null} if there is none. */
	private final String individualId;
	private List<ContextFinding> findings = List.of();

	private final JComboBox<Choice> kindBox = new JComboBox<>();
	private final JComboBox<String> destinationBox = new JComboBox<>(new String[]{I18N.t("assistant.ai_context.destination.external"),
		I18N.t("assistant.ai_context.destination.local")});
	private final JCheckBox freeTextBox = new JCheckBox(I18N.t("assistant.ai_context.free_text"));
	private final JCheckBox instructionsBox = new JCheckBox(I18N.t("assistant.ai_context.instructions"), true);
	private final JComboBox<Integer> budgetBox = new JComboBox<>(BUDGETS);
	private final JTextArea preview = new JTextArea();
	private final JLabel status = new JLabel(I18N.t("assistant.ai_context.looking"));
	private final JButton copyButton = new JButton(I18N.t("assistant.ai_context.copy"));
	private final JButton copyJsonButton = new JButton(I18N.t("assistant.ai_context.copy_json"));
	private ContextResult result;


	/**
	 * @param owner	The window the dialog belongs to.
	 * @param model	The file.
	 * @param selectedId	The record the user is looking at: if it is an individual, the context is about it.
	 * @param provider	What makes the context.
	 */
	public ContextForAiDialog(final Window owner, final FLEFModel model, final String selectedId, final ContextProvider provider){
		super(owner, I18N.t("assistant.ai_context.title"), ModalityType.APPLICATION_MODAL);

		this.model = model;
		this.provider = provider;
		final FLEFRecord selected = (selectedId != null? model.getRecordById(selectedId): null);
		individualId = (IndividualReader.isOfType(selected)? selectedId: null);

		for(final Choice choice : Choice.values())
			if(!choice.needsIndividual || individualId != null)
				kindBox.addItem(choice);
		budgetBox.setSelectedItem(ContextRequest.DEFAULT_TOKEN_BUDGET);

		setLayout(new BorderLayout(6, 6));
		add(createNorth(), BorderLayout.NORTH);
		add(createCenter(), BorderLayout.CENTER);
		add(createSouth(), BorderLayout.SOUTH);

		kindBox.addActionListener(e -> refresh());
		destinationBox.addActionListener(e -> {
			freeTextBox.setEnabled(isExternal());
			refresh();
		});
		freeTextBox.addActionListener(e -> refresh());
		budgetBox.addActionListener(e -> refresh());
		instructionsBox.addActionListener(e -> refresh());

		setDefaultCloseOperation(DISPOSE_ON_CLOSE);
		setPreferredSize(new Dimension(900, 620));
		GUIHelper.installEscapeToClose(this);
		pack();
		setLocationRelativeTo(owner);

		refresh();
	}


	private JPanel createNorth(){
		final JPanel north = new JPanel(new BorderLayout(0, 6));
		north.setBorder(BorderFactory.createEmptyBorder(6, 8, 0, 8));
		north.add(new JLabel(I18N.t("assistant.ai_context.hint")), BorderLayout.NORTH);

		final JPanel options = new JPanel(new GridBagLayout());
		final GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(2, 2, 2, 8);
		c.anchor = GridBagConstraints.WEST;
		c.gridx = 0;
		c.gridy = 0;
		options.add(new JLabel(I18N.t("assistant.ai_context.kind")), c);
		c.gridx = 1;
		options.add(kindBox, c);
		c.gridx = 2;
		options.add(new JLabel(I18N.t("assistant.ai_context.budget")), c);
		c.gridx = 3;
		options.add(budgetBox, c);
		c.gridx = 0;
		c.gridy = 1;
		options.add(new JLabel(I18N.t("assistant.ai_context.destination")), c);
		c.gridx = 1;
		options.add(destinationBox, c);
		c.gridx = 2;
		c.gridwidth = 2;
		options.add(freeTextBox, c);
		c.gridx = 0;
		c.gridy = 2;
		c.gridwidth = 4;
		options.add(instructionsBox, c);
		north.add(options, BorderLayout.CENTER);
		return north;
	}

	private JScrollPane createCenter(){
		preview.setEditable(false);
		preview.setLineWrap(true);
		preview.setWrapStyleWord(true);
		preview.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
		final JScrollPane scroll = new JScrollPane(preview);
		scroll.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8),
			BorderFactory.createTitledBorder(I18N.t("assistant.ai_context.preview"))));
		return scroll;
	}

	private JPanel createSouth(){
		copyButton.addActionListener(e -> copy(false));
		copyJsonButton.addActionListener(e -> copy(true));
		getRootPane().setDefaultButton(copyButton);

		final JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
		buttons.add(copyJsonButton);
		buttons.add(copyButton);

		final JPanel south = new JPanel(new BorderLayout(8, 0));
		south.setBorder(BorderFactory.createEmptyBorder(0, 8, 2, 4));
		south.add(status, BorderLayout.CENTER);
		south.add(buttons, BorderLayout.EAST);
		return south;
	}


	/** Gives the findings of the Research Assistant (call it on the event dispatch thread, when they have been looked at). */
	public void setFindings(final List<ContextFinding> findings){
		this.findings = List.copyOf(findings);
		refresh();
	}

	/** Tells that the findings could not be looked at: the context is made without them. */
	public void setFindingsFailed(){
		status.setText(I18N.t("assistant.ai_context.no_findings"));
	}


	/** @return	What the dialog asks the provider now. */
	ContextRequest request(){
		final Choice choice = (Choice)kindBox.getSelectedItem();
		return new ContextRequest(model, choice.kind, (choice == Choice.RESEARCH_FILE? null: individualId),
			isExternal(), freeTextBox.isSelected() && isExternal(), (Integer)budgetBox.getSelectedItem(), findings, LocalDate.now());
	}

	/** @return	The text the preview shows (what Copy copies, without the instructions if they are not asked for). */
	String previewText(){
		return preview.getText();
	}

	private boolean isExternal(){
		return (destinationBox.getSelectedIndex() == 0);
	}

	private void refresh(){
		if(kindBox.getSelectedItem() == null)
			return;

		try{
			result = provider.build(request());
		}
		catch(final RuntimeException e){
			LOGGER.warn("Cannot make the context for an AI", e);
			result = ContextResult.unavailable(e.toString());
		}

		final boolean available = result.isAvailable();
		copyButton.setEnabled(available);
		copyJsonButton.setEnabled(available);
		preview.setText(available? textToCopy(): result.problem());
		preview.setCaretPosition(0);
		if(!available)
			status.setText(I18N.t("assistant.ai_context.unavailable"));
		else{
			final StringJoiner joiner = new StringJoiner(" – ");
			joiner.add(I18N.tf("assistant.ai_context.tokens", result.estimatedTokens()));
			if(!result.omitted().isEmpty())
				joiner.add(I18N.tf("assistant.ai_context.left_out", result.omitted().size()));
			status.setText(joiner.toString());
		}
	}

	private String textToCopy(){
		return (instructionsBox.isSelected()? I18N.t("assistant.ai_context.header") + "\n\n": "") + result.markdown();
	}

	private void copy(final boolean json){
		if(result == null || !result.isAvailable())
			return;

		try{
			Toolkit.getDefaultToolkit().getSystemClipboard()
				.setContents(new StringSelection(json? result.json(): textToCopy()), null);
			status.setText(I18N.t("assistant.ai_context.copied"));
		}
		catch(final IllegalStateException e){
			//the clipboard is in use by another program: the user may try again
			status.setText(I18N.t("assistant.ai_context.copy_failed"));
		}
	}


	/**
	 * Opens the dialog for the individual the user is looking at, with the findings of the assistant (looked at away from the thread that
	 * edits the file, on a copy that nobody changes). Does nothing if no provider of context is installed. Call it on the event dispatch
	 * thread.
	 *
	 * @param owner	The window the dialog belongs to.
	 * @param model	The file.
	 * @param selectedId	The record the user is looking at.
	 */
	public static void open(final Window owner, final FLEFModel model, final String selectedId){
		final List<ContextProvider> providers = ContextProviders.available();
		if(providers.isEmpty() || model == null)
			return;

		final ContextForAiDialog dialog = new ContextForAiDialog(owner, model, selectedId, providers.getFirst());
		final AiAccessController controller = AiAccessController.shared();
		final FLEFModel snapshot = controller.currentSnapshot();
		if(snapshot != null)
			CompletableFuture
				.supplyAsync(() -> controller.findingsOf(snapshot))
				.whenComplete((list, error) -> SwingUtilities.invokeLater(() -> {
					if(error != null){
						LOGGER.warn("Cannot compute the findings: {}", error.toString());
						dialog.setFindingsFailed();
					}
					else
						dialog.setFindings(list);
				}));
		else
			dialog.setFindingsFailed();
		dialog.setVisible(true);
	}

}
