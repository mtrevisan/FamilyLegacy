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
package io.github.mtrevisan.familylegacy.ui.components.projections.dossier;

import io.github.mtrevisan.familylegacy.dossier.DossierEntry;
import io.github.mtrevisan.familylegacy.dossier.InlineEdits;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.NoteReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PreferredSex;
import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import io.github.mtrevisan.familylegacy.quickentry.LifeFactUpdater;
import io.github.mtrevisan.familylegacy.ui.components.quickentry.LifeFactRow;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import io.github.mtrevisan.familylegacy.ui.helpers.ThemedColor;
import net.miginfocom.swing.MigLayout;
import org.apache.commons.lang3.StringUtils;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Font;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;


/**
 * Edits a row of the dossier beside the view, in the row itself, with no dialog (see {@link InlineEdits} for what can be edited so):
 * {@code Enter} saves and {@code Esc} discards; a button opens the modal editor of the record for what is not here.
 * <p>
 * The editor changes the records through {@link LifeFactUpdater} and {@link InlineEdits}, that keep the audit and give back how to undo:
 * the change is one more step of the undo of the file, as any other made from a view.
 */
final class InlineRowEditor extends JPanel{

	private static final Color BACKGROUND = ThemedColor.of(232, 238, 248);
	private static final Color HINT_COLOR = ThemedColor.of(110, 110, 120);

	/** How the editor ended. */
	enum Outcome{

		/** The user has to fix something (a date that cannot be read): the editor stays. */
		KEEP_OPEN,
		/** Nothing was changed. */
		UNCHANGED,
		/** A record was changed. */
		SAVED

	}


	private final Window owner;
	private final Consumer<Boolean> onDone;
	/** What to do when the user accepts: it says how the editor ended. */
	private Supplier<Outcome> accept = () -> Outcome.UNCHANGED;
	/** Puts the focus on the first field. */
	private Runnable focuser = () -> {};


	/**
	 * @param owner	The window of the dossier.
	 * @param model	The model.
	 * @param entry	The row (it must be {@linkplain InlineEdits#kindOf edited in place}).
	 * @param individualId	The individual the dossier is about.
	 * @param onDone	Tells that the editor is over, and whether a record was changed.
	 * @param onFullEditor	Opens the modal editor of the record of the row (the editor is over when it is called).
	 */
	InlineRowEditor(final Window owner, final FLEFModel model, final DossierEntry entry, final String individualId,
			final Consumer<Boolean> onDone, final Runnable onFullEditor){
		this.owner = owner;
		this.onDone = onDone;

		setLayout(new MigLayout("ins 6 10 6 10,gapx 6,fillx", "[grow,fill]", "[]2[]"));
		setBackground(BACKGROUND);
		setBorder(BorderFactory.createMatteBorder(1, 0, 1, 0, IndividualDossierPanel.HEADER_BORDER));

		final InlineEdits.Kind kind = InlineEdits.kindOf(entry);
		String hintKey = "dossier.inline.hint";
		switch(kind){
			case EVENT -> buildEvent(model, entry, individualId);
			case SEX -> {
				buildSex(model, individualId);
				hintKey = "dossier.inline.hint.sex";
			}
			case NAME_PART -> buildNamePart(model, entry);
			case NOTE -> {
				buildNote(model, entry);
				hintKey = "dossier.inline.hint.note";
			}
			default -> throw new IllegalArgumentException("The row is not edited in place: " + entry.label());
		}

		final JLabel hint = new JLabel(I18N.t(hintKey));
		hint.setFont(IndividualDossierPanel.SUBTITLE_FONT);
		hint.setForeground(HINT_COLOR);
		final JButton more = new JButton(I18N.t("dossier.inline.more"));
		more.setToolTipText(I18N.t("dossier.inline.more.tooltip"));
		more.setFocusable(false);
		more.addActionListener(e -> {
			onDone.accept(false);
			onFullEditor.run();
		});
		final JPanel footer = new JPanel(new MigLayout("ins 0", "[grow]6[]"));
		footer.setOpaque(false);
		footer.add(hint, "growx");
		footer.add(more);
		add(footer, "newline,growx");

		//Esc discards, wherever the focus is inside the editor
		getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "inline-cancel");
		getActionMap().put("inline-cancel", new AbstractAction(){
			@Override
			public void actionPerformed(final ActionEvent e){
				onDone.accept(false);
			}
		});
	}


	/** Puts the focus on the first field of the editor. */
	void focusFirst(){
		SwingUtilities.invokeLater(focuser);
	}

	/** Accepts what was typed, as {@code Enter} does. */
	void commit(){
		final Outcome outcome = accept.get();
		if(outcome != Outcome.KEEP_OPEN)
			onDone.accept(outcome == Outcome.SAVED);
	}


	private void buildEvent(final FLEFModel model, final DossierEntry entry, final String individualId){
		final var event = entry.editRecord();
		final LifeFactRow row = LifeFactRow.titled(owner, model, entry.label());
		final JPanel grid = new JPanel(new MigLayout("ins 0,gapx 6,gapy 2,fillx", "[][grow,fill]"));
		grid.setOpaque(false);
		//(the sidebar is narrow: the place goes on its own line)
		row.addStackedTo(grid);
		row.load(List.of(event), individualId);
		row.setKeys(this::commit, () -> onDone.accept(false));
		add(grid, "growx");

		accept = () -> {
			if(!row.prepare())
				return Outcome.KEEP_OPEN;

			try{
				return (LifeFactUpdater.update(model, event, row.edit()) != LifeFactUpdater.Applied.NOTHING? Outcome.SAVED: Outcome.UNCHANGED);
			}
			catch(final IllegalArgumentException | IllegalStateException e){
				report(e);

				return Outcome.KEEP_OPEN;
			}
		};
		focuser = row::focus;
	}

	private void buildSex(final FLEFModel model, final String individualId){
		final JPanel buttons = new JPanel(new MigLayout("ins 0,gapx 4", "[][][]"));
		buttons.setOpaque(false);
		final SexType current = PreferredSex.of(model.getRecordById(individualId), model);
		for(final SexType sex : new SexType[]{SexType.MALE, SexType.FEMALE, SexType.UNKNOWN}){
			final JButton button = new JButton(I18N.t("enum.individual.sex." + sex.name().toLowerCase(Locale.ROOT)));
			button.setSelected(sex == current);
			if(sex == current)
				button.setFont(button.getFont().deriveFont(Font.BOLD));
			button.addActionListener(e -> {
				try{
					final LifeFactUpdater.Applied applied = LifeFactUpdater.setSex(model, individualId, sex);
					onDone.accept(applied != LifeFactUpdater.Applied.NOTHING);
				}
				catch(final IllegalStateException ise){
					report(ise);
				}
			});
			buttons.add(button);
			if(sex == current)
				focuser = button::requestFocusInWindow;
		}
		add(buttons, "growx");
	}

	private void buildNamePart(final FLEFModel model, final DossierEntry entry){
		final JTextField field = new JTextField(entry.value());
		field.selectAll();
		field.addActionListener(e -> commit());
		add(field, "growx");

		final var individual = entry.editRecord();
		accept = () -> {
			if(StringUtils.isBlank(field.getText()))
				return Outcome.UNCHANGED;

			try{
				return (InlineEdits.setNamePart(model, individual, entry.part(), field.getText()) != LifeFactUpdater.Applied.NOTHING
					? Outcome.SAVED: Outcome.UNCHANGED);
			}
			catch(final IllegalStateException ise){
				report(ise);

				return Outcome.KEEP_OPEN;
			}
		};
		focuser = field::requestFocusInWindow;
	}

	private void buildNote(final FLEFModel model, final DossierEntry entry){
		final var note = entry.focus();
		final JTextArea area = new JTextArea(StringUtils.defaultString(NoteReader.extractText(note)), 4, 30);
		area.setLineWrap(true);
		area.setWrapStyleWord(true);
		area.setFont(IndividualDossierPanel.VALUE_FONT);
		//Enter saves, Shift+Enter (or Ctrl+Enter) starts a new line
		area.getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "inline-accept");
		area.getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.SHIFT_DOWN_MASK), "insert-break");
		area.getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.CTRL_DOWN_MASK), "insert-break");
		area.getActionMap().put("inline-accept", new AbstractAction(){
			@Override
			public void actionPerformed(final ActionEvent e){
				commit();
			}
		});
		area.selectAll();
		add(new JScrollPane(area), "growx");

		accept = () -> {
			if(StringUtils.isBlank(area.getText()))
				return Outcome.UNCHANGED;

			try{
				return (InlineEdits.setNoteText(model, note, area.getText()) != LifeFactUpdater.Applied.NOTHING? Outcome.SAVED: Outcome.UNCHANGED);
			}
			catch(final IllegalStateException ise){
				report(ise);

				return Outcome.KEEP_OPEN;
			}
		};
		focuser = area::requestFocusInWindow;
	}

	private void report(final RuntimeException e){
		MessageDialogs.show(this, I18N.tf("dossier.inline.failed", StringUtils.defaultString(e.getMessage())), I18N.t("validation.title"),
			JOptionPane.ERROR_MESSAGE);
	}

}
