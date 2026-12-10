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
package io.github.mtrevisan.familylegacy.ui.tools.files.importation;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.merger.FileJoin;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.SortableTable;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import org.apache.commons.lang3.StringUtils;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Window;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;


/**
 * What adding another file to the open one would do, shown before anything is written: what is united with what the open file has, what
 * is new, which pairs are only probable, and whether the people of the other file join the tree of the open one or stay in branches of
 * their own. The user chooses how much is united without asking, and whether the new people are tagged; ESC leaves everything as it was.
 */
public final class JoinPreviewDialog extends JDialog{

	/** What the user decided. */
	public enum Choice{
		/** Write the result into the open file. */
		ADD,
		/** The other way of uniting was chosen: the comparison is to be made again. */
		AGAIN,
		/** Nothing is written. */
		CANCEL
	}


	private final JRadioButton certain = new JRadioButton(I18N.t("dialog.join.mode.certain"));
	private final JRadioButton likely = new JRadioButton(I18N.t("dialog.join.mode.likely"));
	private final JRadioButton proposeOnly = new JRadioButton(I18N.t("dialog.join.mode.propose"));
	private final JCheckBox tag;
	private final FileJoin.Mode mode;
	private final FileJoin.Preview preview;
	/** The branches that join nobody, with a check box each: unchecked, it is left out. */
	private DefaultTableModel branchesModel;
	/** The probable pairs, with a check box each: checked, they are united now. */
	private DefaultTableModel pairsModel;

	private Choice choice = Choice.CANCEL;


	/**
	 * @param fileName	The name of the other file.
	 * @param importedTag	The tag the new people would get.
	 * @param discarded	How many items the importer could not keep (0 for a FLEF file).
	 */
	public JoinPreviewDialog(final Window owner, final String fileName, final FLEFModel merged, final FileJoin.Preview preview,
			final FileJoin.Mode mode, final String importedTag, final int discarded){
		super(owner, I18N.tf("dialog.join.title", fileName), ModalityType.APPLICATION_MODAL);

		this.mode = mode;
		this.preview = preview;
		tag = new JCheckBox(I18N.tf("dialog.join.tag", importedTag), true);

		final JPanel content = new JPanel();
		content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
		content.setBorder(BorderFactory.createEmptyBorder(8, 8, 4, 8));

		content.add(label(summary(preview, discarded)));
		content.add(Box.createVerticalStrut(6));
		content.add(table(I18N.t("dialog.join.kinds"), kinds(preview), 130,
			I18N.t("dialog.join.column.kind"), I18N.t("dialog.join.column.united"), I18N.t("dialog.join.column.added")));
		content.add(Box.createVerticalStrut(6));
		content.add(label(joins(preview.connectivity())));
		if(!preview.connectivity().separate().isEmpty()){
			branchesModel = readOnly(0, I18N.t("dialog.join.column.add"), I18N.t("dialog.join.column.branch"),
				I18N.t("dialog.join.column.people"), I18N.t("dialog.join.column.probable"));
			for(final FileJoin.Branch branch : preview.connectivity().separate())
				branchesModel.addRow(new Object[]{Boolean.TRUE, branch.name(), branch.size(), branch.probableMatches()});
			content.add(scroll(I18N.t("dialog.join.branches"), branchesModel, 110));
		}
		if(!preview.probable().isEmpty()){
			content.add(Box.createVerticalStrut(6));
			pairsModel = readOnly(0, I18N.t("dialog.join.column.unite"), I18N.t("dialog.join.column.kind"),
				I18N.t("dialog.join.column.open"), I18N.t("dialog.join.column.other"), I18N.t("dialog.join.column.probability"));
			for(final FileJoin.Probable pair : preview.probable())
				pairsModel.addRow(new Object[]{Boolean.FALSE, kindLabel(pair.kind()), describe(merged.getRecordById(pair.openId())),
					describe(merged.getRecordById(pair.incomingId())), String.format(Locale.ROOT, "%.0f%%", pair.probability() * 100.)});
			content.add(label(I18N.tf("dialog.join.probable", preview.probable().size())));
			content.add(scroll(null, pairsModel, 110));
		}

		content.add(Box.createVerticalStrut(8));
		final ButtonGroup group = new ButtonGroup();
		group.add(certain);
		group.add(likely);
		group.add(proposeOnly);
		switch(mode){
			case UNITE_CERTAIN -> certain.setSelected(true);
			case UNITE_LIKELY -> likely.setSelected(true);
			case PROPOSE_ONLY -> proposeOnly.setSelected(true);
		}
		for(final JRadioButton radio : new JRadioButton[]{certain, likely, proposeOnly}){
			radio.setAlignmentX(LEFT_ALIGNMENT);
			radio.addActionListener(e -> {
				//the comparison is made again with the other choice
				final FileJoin.Mode chosen = selectedMode();
				if(chosen != this.mode){
					choice = Choice.AGAIN;
					dispose();
				}
			});
			content.add(radio);
		}
		tag.setAlignmentX(LEFT_ALIGNMENT);
		tag.setEnabled(!preview.newPeople().isEmpty());
		content.add(Box.createVerticalStrut(4));
		content.add(tag);

		setLayout(new BorderLayout());
		add(content, BorderLayout.CENTER);
		add(GUIHelper.createButtonPanel(this, I18N.t("dialog.join.add"), () -> {
			choice = Choice.ADD;
			dispose();
		}, () -> {
			choice = Choice.CANCEL;
			dispose();
		}), BorderLayout.SOUTH);
		GUIHelper.installEscapeToClose(this);

		pack();
		setLocationRelativeTo(owner);
	}


	public Choice choice(){
		return choice;
	}

	/** @return	The mode the user selected (the one the dialog was given, unless {@link Choice#AGAIN}). */
	public FileJoin.Mode selectedMode(){
		return (certain.isSelected()? FileJoin.Mode.UNITE_CERTAIN: (likely.isSelected()? FileJoin.Mode.UNITE_LIKELY: FileJoin.Mode.PROPOSE_ONLY));
	}

	/** @return	What the user decided about the branches and the probable pairs (the table is read by model rows, whatever the sorting). */
	public FileJoin.Selection selection(){
		final Set<String> leftOut = new HashSet<>();
		if(branchesModel != null)
			for(int row = 0; row < branchesModel.getRowCount(); row ++)
				if(!Boolean.TRUE.equals(branchesModel.getValueAt(row, 0)))
					leftOut.add(preview.connectivity().separate().get(row).representativeId());
		final Set<String> unite = new HashSet<>();
		if(pairsModel != null)
			for(int row = 0; row < pairsModel.getRowCount(); row ++)
				if(Boolean.TRUE.equals(pairsModel.getValueAt(row, 0)))
					unite.add(preview.probable().get(row).hypothesisId());
		return new FileJoin.Selection(leftOut, unite);
	}

	public boolean tagNewPeople(){
		return tag.isSelected();
	}


	private static String summary(final FileJoin.Preview preview, final int discarded){
		final int unitedPeople = preview.united()
			.getOrDefault("individual", 0);
		final StringBuilder sb = new StringBuilder(I18N.tf("dialog.join.summary", preview.incomingPeople(), unitedPeople,
			preview.newPeople().size()));
		if(preview.isEmpty())
			sb.append(' ').append(I18N.t("dialog.join.nothing"));
		if(discarded > 0)
			sb.append(' ').append(I18N.tf("dialog.join.discarded", discarded));
		return sb.toString();
	}

	private static String joins(final FileJoin.Connectivity connectivity){
		if(connectivity.unitedPeople() == 0 && connectivity.attachedPeople() == 0)
			return I18N.t("dialog.join.joins.none");

		final StringBuilder sb = new StringBuilder(I18N.tf("dialog.join.joins.attached", connectivity.unitedPeople(),
			connectivity.attachedPeople()));
		if(connectivity.separate().isEmpty())
			sb.append(' ').append(I18N.t("dialog.join.joins.all"));
		else{
			int people = 0;
			for(final FileJoin.Branch branch : connectivity.separate())
				people += branch.size();
			sb.append(' ').append(I18N.tf("dialog.join.joins.separate", connectivity.separate().size(), people));
		}
		return sb.toString();
	}

	private static Object[][] kinds(final FileJoin.Preview preview){
		final Set<String> kinds = new TreeSet<>(preview.added().keySet());
		kinds.addAll(preview.united().keySet());
		final Object[][] rows = new Object[kinds.size()][];
		int i = 0;
		for(final String kind : kinds)
			rows[i ++] = new Object[]{kindLabel(kind), preview.united().getOrDefault(kind, 0), preview.added().getOrDefault(kind, 0)};
		return rows;
	}

	/** @return	The name of a kind of record: the translated one if there is one, else the tag itself in words. */
	static String kindLabel(final String kind){
		final String lower = kind.toLowerCase(Locale.ROOT);
		return I18N.t("dialog.join.kind." + lower, StringUtils.capitalize(lower.replace('_', ' ')));
	}

	/** @return	A short description of the record that tells it to the user. */
	private static String describe(final FLEFRecord record){
		if(record == null)
			return StringUtils.EMPTY;

		return (FileJoin.nameOf(record) + " [" + record.getId() + "]");
	}

	private static JLabel label(final String text){
		final JLabel label = new JLabel("<html><body style='width: 560px'>" + escapeHtml(text) + "</body></html>");
		label.setAlignmentX(LEFT_ALIGNMENT);
		return label;
	}

	private static JScrollPane table(final String title, final Object[][] rows, final int height, final String... columns){
		final DefaultTableModel model = readOnly(columns);
		for(final Object[] row : rows)
			model.addRow(row);
		return scroll(title, model, height);
	}

	private static JScrollPane scroll(final String title, final DefaultTableModel model, final int height){
		final JTable table = new SortableTable(model);
		table.setAutoCreateRowSorter(true);
		final JScrollPane scroll = new JScrollPane(table);
		if(title != null)
			scroll.setBorder(BorderFactory.createTitledBorder(title));
		scroll.setPreferredSize(new Dimension(620, height));
		scroll.setAlignmentX(LEFT_ALIGNMENT);
		return scroll;
	}

	private static DefaultTableModel readOnly(final String... columns){
		return readOnly(-1, columns);
	}

	/** @param editable	The column with the check box, the only one that can be changed ({@code -1} for none). */
	private static DefaultTableModel readOnly(final int editable, final String... columns){
		return new DefaultTableModel(columns, 0){
			@Override
			public boolean isCellEditable(final int row, final int column){
				return (column == editable);
			}

			@Override
			public Class<?> getColumnClass(final int column){
				return (getRowCount() > 0 && getValueAt(0, column) != null? getValueAt(0, column).getClass(): Object.class);
			}
		};
	}

	private static String escapeHtml(final String text){
		return StringUtils.replaceEach(text, new String[]{"&", "<", ">"}, new String[]{"&amp;", "&lt;", "&gt;"});
	}

}
