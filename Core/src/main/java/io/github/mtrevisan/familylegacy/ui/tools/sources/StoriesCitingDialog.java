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
package io.github.mtrevisan.familylegacy.ui.tools.sources;

import io.github.mtrevisan.familylegacy.dossier.StoryMentions;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.RecordDisplay;
import io.github.mtrevisan.familylegacy.io.model.readers.NoteReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;
import io.github.mtrevisan.familylegacy.ui.api.RecordDialog;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolDialogs;
import io.github.mtrevisan.familylegacy.ui.handlers.HandlerRegistry;
import org.apache.commons.lang3.StringUtils;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;


/**
 * The stories that link to a record (see {@link StoryMentions}), one per row; a row opens the editor of the record the story is written
 * in, on the story. The stories of the records that the privacy policy hides are not listed.
 */
final class StoriesCitingDialog extends JDialog{

	/** How long the text of a story is in a row. */
	private static final int SNIPPET_LENGTH = 90;

	private final FLEFModel model;
	private final DefaultListModel<Row> rows = new DefaultListModel<>();
	private final JList<Row> list = new JList<>(rows);
	private final JLabel header = new JLabel();
	private final String targetId;


	/** A story in the list: where it is written, and what it says. */
	record Row(StoryMentions.Mention mention, String text){

		@Override
		public String toString(){
			return text;
		}

	}


	private StoriesCitingDialog(final Window owner, final FLEFModel model, final FLEFRecord target){
		super(owner, I18N.tf("dialog.stories_citing.title", describe(model, target)), ModalityType.APPLICATION_MODAL);

		this.model = model;
		targetId = target.getId();
		ToolDialogs.installEscapeToClose(this);

		for(final Row row : rowsOf(model, target.getId()))
			rows.addElement(row);

		initComponents();
	}

	static void open(final Window owner, final FLEFModel model, final FLEFRecord target){
		final StoriesCitingDialog dialog = new StoriesCitingDialog(owner, model, target);
		dialog.pack();
		dialog.setLocationRelativeTo(owner);
		dialog.setVisible(true);
	}

	/** @return	A row for each story that links to the record, in the order of the file. */
	static List<Row> rowsOf(final FLEFModel model, final String recordId){
		final List<Row> result = new ArrayList<>();
		for(final StoryMentions.Mention mention : StoryMentions.of(model, recordId)){
			if(PrivacyService.isHidden(model, mention.owner()))
				continue;

			final String title = FLEFRecordHelper.getChildValue(mention.story(), NoteReader.TAG_TITLE);
			final String snippet = StringUtils.abbreviate(StringUtils.normalizeSpace(StringUtils.defaultString(NoteReader.extractText(mention.story()))),
				SNIPPET_LENGTH);
			final String what = (StringUtils.isNotEmpty(title)? title: snippet);
			result.add(new Row(mention, describe(model, mention.owner()) + " — " + what));
		}
		return result;
	}

	private static String describe(final FLEFModel model, final FLEFRecord record){
		try{
			return RecordDisplay.describe(record, model);
		}
		catch(final RuntimeException ignored){
			return StringUtils.defaultString(record.getId());
		}
	}


	private void initComponents(){
		setDefaultCloseOperation(DISPOSE_ON_CLOSE);
		setLayout(new BorderLayout(0, 6));

		header.setText(rows.isEmpty()? I18N.t("text.stories_citing.empty"): I18N.tf("text.stories_citing.count", rows.size()));
		header.setBorder(BorderFactory.createEmptyBorder(8, 10, 0, 10));

		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		list.setToolTipText(I18N.t("tooltip.stories_citing.list"));
		list.addMouseListener(new MouseAdapter(){
			@Override
			public void mouseClicked(final MouseEvent e){
				if(e.getClickCount() == 2)
					openSelected();
			}
		});

		final JButton open = new JButton(I18N.t("button.stories_citing.open"));
		open.setToolTipText(I18N.t("tooltip.stories_citing.open"));
		open.addActionListener(e -> openSelected());
		open.setEnabled(false);
		list.addListSelectionListener(e -> open.setEnabled(list.getSelectedIndex() >= 0));
		if(!rows.isEmpty())
			list.setSelectedIndex(0);

		final JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING, 6, 6));
		buttons.add(open);

		add(header, BorderLayout.NORTH);
		add(new JScrollPane(list), BorderLayout.CENTER);
		add(buttons, BorderLayout.SOUTH);
		setPreferredSize(new Dimension(640, 360));
	}

	private void openSelected(){
		final Row row = list.getSelectedValue();
		if(row == null)
			return;

		final FLEFRecord owner = row.mention().owner();
		final RecordDialog editor = HandlerRegistry.getHandler(owner.getTag()).createEditDialog(this, model, owner);
		editor.showEntry(StoryMentions.editorTab(owner), row.mention().story());
		editor.setVisible(true);
		if(editor.isSaved()){
			//(the stories that link to the record may have changed)
			final int selected = list.getSelectedIndex();
			rows.clear();
			for(final Row current : rowsOf(model, targetId))
				rows.addElement(current);
			header.setText(rows.isEmpty()? I18N.t("text.stories_citing.empty"): I18N.tf("text.stories_citing.count", rows.size()));
			if(!rows.isEmpty())
				list.setSelectedIndex(Math.min(selected, rows.size() - 1));
		}
	}

}
