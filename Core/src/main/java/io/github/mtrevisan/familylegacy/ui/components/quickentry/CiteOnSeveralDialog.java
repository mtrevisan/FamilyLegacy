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
package io.github.mtrevisan.familylegacy.ui.components.quickentry;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.quickentry.CitationBatch;
import io.github.mtrevisan.familylegacy.quickentry.RecordRef;
import io.github.mtrevisan.familylegacy.quickentry.SourceLookup;
import io.github.mtrevisan.familylegacy.quickentry.SourceQuickEntry;
import io.github.mtrevisan.familylegacy.ui.components.searches.service.RecordSelectionDialog;
import io.github.mtrevisan.familylegacy.ui.handlers.SourceHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.DialogChangeGuard;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.HintTextField;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import io.github.mtrevisan.familylegacy.ui.helpers.PickMenu;
import io.github.mtrevisan.familylegacy.ui.helpers.StatusMessages;
import net.miginfocom.swing.MigLayout;
import org.apache.commons.lang3.StringUtils;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import java.awt.Dimension;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;


/**
 * One citation on several records: the source and the locator are chosen once, the records (the events, the attributes and the
 * relationships of a person) are ticked, and one citation for each is made (see {@link CitationBatch}), in the step that the closing of
 * this dialog makes undoable.
 * <p>
 * The source is picked from the file with the right button of the mouse, as every reference; a title that is typed is looked for among
 * the sources, and if it is not there the source is made (only a title, as in the quick citation).
 */
public final class CiteOnSeveralDialog extends JDialog{

	private static final int LOOKUP_LIMIT = 10;


	/**
	 * A record the citation can be put on.
	 *
	 * @param record	The record (an event, an attribute or a relationship).
	 * @param label	What the user sees.
	 */
	public record Candidate(FLEFRecord record, String label){}


	private final FLEFModel model;
	private final HintTextField sourceField = new HintTextField(40);
	private final JTextField locatorField = new JTextField(40);
	private final List<JCheckBox> boxes = new ArrayList<>();
	private final List<Candidate> candidates;

	private String pickedId;
	private String pickedText;
	private CitationBatch.Applied applied;
	/** The id of the source that the citations were made with. */
	private String usedSourceId;
	private final PickerCreations creations;

	private LifeFactRow.Asker asker = (parent, message, title, options) -> {
		final Object choice = MessageDialogs.choose(parent, message, title, options.toArray(), options.getFirst());
		return (choice instanceof String picked? options.indexOf(picked): -1);
	};
	private LifeFactRow.Reporter reporter = (parent, message) -> MessageDialogs.show(parent, message, I18N.t("validation.title"),
		JOptionPane.ERROR_MESSAGE);


	/**
	 * @param owner	The window that owns the dialog.
	 * @param model	The model.
	 * @param candidates	The records the citation can be put on.
	 * @param preselected	The ones that are ticked at first.
	 * @return	What was done ({@code null} if the dialog was not confirmed).
	 */
	public static CitationBatch.Applied show(final Window owner, final FLEFModel model, final List<Candidate> candidates,
			final Set<FLEFRecord> preselected){
		final CiteOnSeveralDialog dialog = new CiteOnSeveralDialog(owner, model, candidates, preselected);
		dialog.setVisible(true);

		return dialog.applied;
	}


	CiteOnSeveralDialog(final Window owner, final FLEFModel model, final List<Candidate> candidates, final Set<FLEFRecord> preselected){
		super(owner, I18N.t("dialog.cite_on_several.title"), ModalityType.APPLICATION_MODAL);

		this.model = model;
		this.creations = new PickerCreations(model);
		this.candidates = List.copyOf(candidates);

		sourceField.setToolTipText(I18N.t("dialog.cite_on_several.source.tooltip"));
		sourceField.setHint(I18N.t("dialog.cite_on_several.source.hint"));
		locatorField.setToolTipText(I18N.t("dialog.quick_citation.locator.tooltip"));
		//a source of the file is picked with the right button of the mouse, as every reference
		PickMenu.install(sourceField, this::pickSource, null);

		final JPanel list = new JPanel(new MigLayout("ins 4,wrap 1,gapy 2"));
		for(final Candidate candidate : this.candidates){
			final JCheckBox box = new JCheckBox(candidate.label(), preselected.contains(candidate.record()));
			boxes.add(box);
			list.add(box);
		}
		final JScrollPane scroll = new JScrollPane(list);
		scroll.setPreferredSize(new Dimension(460, Math.min(300, 40 + 24 * this.candidates.size())));

		final JButton all = new JButton(I18N.t("dialog.cite_on_several.all"));
		all.addActionListener(e -> boxes.forEach(box -> box.setSelected(true)));
		final JButton none = new JButton(I18N.t("dialog.cite_on_several.none"));
		none.addActionListener(e -> boxes.forEach(box -> box.setSelected(false)));

		setLayout(new MigLayout("ins 10,hidemode 3,fillx,gapy 5", "[right]rel[grow,fill]"));
		add(GUIHelper.labelFor(GUIHelper.requiredLabel("dialog.cite_on_several.source"), sourceField));
		add(sourceField, "growx,wrap");
		add(GUIHelper.labelFor(I18N.l("dialog.quick_citation.locator"), locatorField));
		add(locatorField, "growx,wrap");
		add(scroll, "span 2,growx,wrap");
		add(all, "span 2,split 2,left");
		add(none, "wrap");
		add(GUIHelper.createButtonPanel(this, this::onOk, DialogChangeGuard.guard(this, this::dispose)), "span 2,growx");

		pack();
		setLocationRelativeTo(owner);
	}


	/** A source that a picker made and that the citations do not use (the dialog was cancelled, or another source was chosen) is not left in the file. */
	@Override
	public void dispose(){
		creations.discardExcept(usedSourceId != null? List.of(usedSourceId): List.of());
		super.dispose();
	}

	/** @return	What was done ({@code null} if the dialog was not confirmed). */
	CitationBatch.Applied applied(){
		return applied;
	}

	void setAsker(final LifeFactRow.Asker asker){
		this.asker = asker;
	}

	void setReporter(final LifeFactRow.Reporter reporter){
		this.reporter = reporter;
	}

	/** Ticks or clears the record of the position (for the tests, that cannot click). */
	void setTicked(final int index, final boolean ticked){
		boxes.get(index).setSelected(ticked);
	}

	void setSourceText(final String text){
		sourceField.setText(text);
	}

	void setLocatorText(final String text){
		locatorField.setText(text);
	}

	/** Makes the citations. The user stays here if something is not right. */
	void onOk(){
		final String title = StringUtils.normalizeSpace(sourceField.getText());
		if(title.isEmpty()){
			reporter.report(this, I18N.tf("validation.required", I18N.t("dialog.cite_on_several.source")));
			sourceField.requestFocusInWindow();

			return;
		}

		final List<FLEFRecord> targets = new ArrayList<>();
		for(int i = 0; i < boxes.size(); i ++)
			if(boxes.get(i).isSelected())
				targets.add(candidates.get(i).record());
		if(targets.isEmpty()){
			reporter.report(this, I18N.t("dialog.cite_on_several.none_ticked"));

			return;
		}

		final String sourceId = decideSource(title);
		if(sourceId == null)
			return;

		usedSourceId = sourceId;
		applied = CitationBatch.cite(CitationBatch.citation(sourceId, StringUtils.normalizeSpace(locatorField.getText()), List.of()), targets);
		StatusMessages.shared()
			.show(I18N.tf("status.cite_on_several", applied.changed().size(), applied.skipped().size()));
		dispose();
	}

	/** @return	The source meant by the title (made if it is a new one), {@code null} if the user did not decide. */
	private String decideSource(final String title){
		if(pickedId != null && title.equals(pickedText))
			return pickedId;

		final List<FLEFRecord> found = SourceLookup.find(model, title, LOOKUP_LIMIT);
		if(found.isEmpty())
			return SourceQuickEntry.createSource(model, title, RecordRef.NONE)
				.sourceId();

		final SourceHandler handler = SourceHandler.getInstance();
		final List<String> options = new ArrayList<>(found.size() + 1);
		for(final FLEFRecord candidate : found)
			options.add(handler.getDisplayText(candidate, model));
		options.add(I18N.tf("dialog.cite_on_several.source.create", title));
		final int index = asker.choose(sourceField, I18N.tf("dialog.cite_on_several.source.choose.message", title),
			I18N.t("dialog.cite_on_several.source.choose.title"), options);
		if(index < 0)
			return null;

		return (index < found.size()
			? found.get(index).getId()
			: SourceQuickEntry.createSource(model, title, RecordRef.NONE).sourceId());
	}

	private void pickSource(){
		final FLEFRecord[] picked = {null};
		creations.watch(() -> {
			@SuppressWarnings("unchecked")
			final RecordSelectionDialog dialog = RecordSelectionDialog.createWithAllowRecordCreation(this, model,
				(record, handler) -> picked[0] = record, SourceHandler.class);
			dialog.setVisible(true);
		});

		if(picked[0] == null || !SourceHandler.isOfType(picked[0]))
			return;

		pickedId = picked[0].getId();
		pickedText = StringUtils.normalizeSpace(SourceHandler.getInstance().getDisplayText(picked[0], model));
		sourceField.setText(pickedText);
	}

}
