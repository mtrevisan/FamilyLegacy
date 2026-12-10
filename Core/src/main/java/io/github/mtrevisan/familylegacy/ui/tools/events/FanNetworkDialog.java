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
package io.github.mtrevisan.familylegacy.ui.tools.events;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.RecordDisplay;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.social.FanConnection;
import io.github.mtrevisan.familylegacy.social.FanConnectionService;
import io.github.mtrevisan.familylegacy.social.FanConnectionText;
import io.github.mtrevisan.familylegacy.social.FanGraph;
import io.github.mtrevisan.familylegacy.social.FanService;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContext;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolDialogs;
import io.github.mtrevisan.familylegacy.ui.components.searches.service.RecordSelectionDialog;
import io.github.mtrevisan.familylegacy.ui.handlers.IndividualHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.HintTextField;
import io.github.mtrevisan.familylegacy.ui.helpers.PickMenu;
import org.apache.commons.lang3.StringUtils;

import javax.swing.BorderFactory;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;


/**
 * The FAN network of an individual as a graph (witnesses, godparents, neighbours, employers, associates: everybody who appears with it
 * in the same events), and the answer to "why are these two individuals connected?" for any two individuals.
 * <p>
 * The graph shows the strongest people of the FAN table around the individual (see {@link FanService#graph(String, int)}). A click on a
 * person fills the second side of the question, a double-click centres the graph on that person; the two sides can also be picked from
 * the whole file, with the right button of the mouse. The answer (see {@link FanConnectionService}) lists the kinship, the events, the
 * groups, the places and the sources the two have in common. Nothing is created or changed.
 * </p>
 */
public final class FanNetworkDialog extends JDialog{

	static final int DEFAULT_PEOPLE = 20;
	private static final int MAX_PEOPLE = 60;

	private final FLEFModel model;
	private final FanService fanService;
	private final FanConnectionService connectionService;

	private final HintTextField centreField = new HintTextField(StringUtils.EMPTY, 28);
	private final JSpinner peopleSpinner = new JSpinner(new SpinnerNumberModel(DEFAULT_PEOPLE, 1, MAX_PEOPLE, 1));
	private final FanGraphPanel graphPanel = new FanGraphPanel();
	private final HintTextField firstField = new HintTextField(StringUtils.EMPTY, 28);
	private final HintTextField secondField = new HintTextField(StringUtils.EMPTY, 28);
	private final JTextArea answerArea = new JTextArea(9, 60);
	private final JLabel statusLabel = new JLabel(StringUtils.SPACE);
	private String centreId;
	private String firstId;
	private String secondId;


	/**
	 * @param context	The context of the tool.
	 * @param individualId	The individual to start from, {@code null} for none.
	 */
	public FanNetworkDialog(final ToolContext context, final String individualId){
		super(context.owner(), I18N.t("dialog.fan_network.title"), ModalityType.APPLICATION_MODAL);

		model = context.model();
		fanService = new FanService(model);
		connectionService = new FanConnectionService(model);

		graphPanel.onSelect(this::select);
		graphPanel.onCentre(id -> {
			centre(id);
			reload();
		});

		setLayout(new BorderLayout(6, 6));
		add(createTop(), BorderLayout.NORTH);
		final JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, graphPanel, createAnswer());
		split.setResizeWeight(0.7);
		split.setBorder(null);
		add(split, BorderLayout.CENTER);
		add(GUIHelper.createStatusFooter(statusLabel, ToolDialogs.createCopyButton(answerArea)), BorderLayout.SOUTH);

		setPreferredSize(new Dimension(980, 760));

		ToolDialogs.installEscapeToClose(this);

		pack();
		setLocationRelativeTo(context.owner());

		final FLEFRecord individual = (individualId != null? model.getRecordById(individualId): null);
		if(IndividualHandler.isOfType(individual))
			centre(individualId);
		reload();
	}


	private JPanel createTop(){
		final JPanel top = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 4));
		top.add(GUIHelper.labelFor(I18N.l("dialog.fan_network.individual"), centreField));
		centreField.setEditable(false);
		centreField.setToolTipText(I18N.t("tooltip.pick.individual"));
		//the individual is picked with the right button of the mouse (or a double-click), as every reference
		PickMenu.install(centreField, () -> {
			final FLEFRecord chosen = chooseIndividual();
			if(chosen != null){
				centre(chosen.getId());
				reload();
			}
		}, null);
		top.add(centreField);

		top.add(GUIHelper.labelFor(I18N.l("dialog.fan_network.people"), peopleSpinner));
		peopleSpinner.setToolTipText(I18N.t("dialog.fan_network.people.tooltip"));
		peopleSpinner.addChangeListener(e -> reload());
		top.add(peopleSpinner);
		return top;
	}

	private JPanel createAnswer(){
		final JPanel who = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 4));
		who.add(GUIHelper.labelFor(I18N.l("dialog.fan_network.first"), firstField));
		firstField.setEditable(false);
		firstField.setToolTipText(I18N.t("tooltip.pick.individual"));
		PickMenu.install(firstField, () -> {
			final FLEFRecord chosen = chooseIndividual();
			if(chosen != null){
				pickFirst(chosen.getId());
				explain();
			}
		}, null);
		who.add(firstField);
		who.add(GUIHelper.labelFor(I18N.l("dialog.fan_network.second"), secondField));
		secondField.setEditable(false);
		secondField.setToolTipText(I18N.t("tooltip.pick.individual"));
		PickMenu.install(secondField, () -> {
			final FLEFRecord chosen = chooseIndividual();
			if(chosen != null){
				pickSecond(chosen.getId());
				explain();
			}
		}, null);
		who.add(secondField);

		answerArea.setEditable(false);
		answerArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
		answerArea.setText(I18N.t("dialog.fan_network.hint"));

		final JPanel panel = new JPanel(new BorderLayout(4, 4));
		panel.setBorder(BorderFactory.createTitledBorder(I18N.t("dialog.fan_network.why")));
		panel.add(who, BorderLayout.NORTH);
		panel.add(new JScrollPane(answerArea), BorderLayout.CENTER);
		return panel;
	}


	/** A person of the graph was clicked: the answer is about the centre (or the first side, if the user picked one) and that person. */
	void select(final String id){
		if(firstId == null)
			pickFirst(centreId);
		pickSecond(id);
		explain();
	}

	/** Makes an individual the centre of the graph: the first side of the question is the centre, the second is cleared. */
	private void centre(final String id){
		centreId = id;
		centreField.setText(describe(id));
		pickFirst(id);
		pickSecond(null);
	}

	private void pickFirst(final String id){
		firstId = id;
		firstField.setText(describe(id));
	}

	private void pickSecond(final String id){
		secondId = id;
		secondField.setText(describe(id));
	}

	private String describe(final String id){
		final FLEFRecord record = (id != null? model.getRecordById(id): null);
		return (record != null? RecordDisplay.describe(record, model): StringUtils.EMPTY);
	}

	private void reload(){
		final FanGraph graph = (centreId != null
			? fanService.graph(centreId, ((Number)peopleSpinner.getValue()).intValue())
			: FanGraph.empty());
		graphPanel.setGraph(graph);

		statusLabel.setText(centreId == null? StringUtils.SPACE: I18N.tf("text.fan.graph.status", Math.max(0, graph.nodes().size() - 1)));
		explain();
	}

	private void explain(){
		if(firstId == null || secondId == null){
			answerArea.setText(I18N.t("dialog.fan_network.hint"));
			return;
		}

		final FanConnection connection = connectionService.explain(firstId, secondId);
		answerArea.setText(String.join("\n", FanConnectionText.lines(connection, model)));
		answerArea.setCaretPosition(0);
	}

	private FLEFRecord chooseIndividual(){
		final FLEFRecord[] chosen = new FLEFRecord[1];
		@SuppressWarnings("unchecked")
		final RecordSelectionDialog dialog = RecordSelectionDialog.create(this, model, (record, handler) -> chosen[0] = record,
			IndividualHandler.class);
		dialog.setVisible(true);
		return chosen[0];
	}


	/** @return the text of the answer to the question (for the tests) */
	String answerText(){
		return answerArea.getText();
	}

	/** @return the graph panel (for the tests) */
	FanGraphPanel graphPanel(){
		return graphPanel;
	}

}
