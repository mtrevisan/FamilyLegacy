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
package io.github.mtrevisan.familylegacy.ui.proposals;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.proposals.Proposal;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;


/**
 * The proposals that wait for the user: what an AI program suggested, why, about which records, and from whom. <b>Accept</b> opens the
 * usual editor with the values of the proposal (nothing is stored until the user confirms it there, and ESC there creates nothing);
 * <b>Discard</b> forgets it. A proposal arriving while the window is open appears in the list.
 */
public final class ProposalsDialog extends JDialog{

	private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());
	private static final String[] COLUMNS = {"proposals.column.kind", "proposals.column.title", "proposals.column.about", "proposals.column.from",
		"proposals.column.received", "proposals.column.expires"};
	private static final int[] WIDTHS = {90, 300, 180, 140, 120, 120};


	private final ProposalsController controller;
	private final Supplier<FLEFModel> liveModel;
	private final Runnable refresh = () -> SwingUtilities.invokeLater(this::refresh);

	private final ProposalTableModel tableModel = new ProposalTableModel();
	private final JTable table = new JTable(tableModel);
	private final JTextArea detail = new JTextArea();
	private final JLabel status = new JLabel();
	private final JButton acceptButton = new JButton(I18N.t("proposals.accept"));
	private final JButton discardButton = new JButton(I18N.t("proposals.discard"));


	/**
	 * @param owner	The window the dialog belongs to.
	 * @param controller	The inbox.
	 * @param liveModel	Gives the file being edited (the editors write into it, when the user confirms them).
	 */
	public ProposalsDialog(final Window owner, final ProposalsController controller, final Supplier<FLEFModel> liveModel){
		super(owner, I18N.t("proposals.title"), ModalityType.APPLICATION_MODAL);

		this.controller = controller;
		this.liveModel = liveModel;

		setLayout(new BorderLayout(6, 6));
		add(createNorth(), BorderLayout.NORTH);
		add(createCenter(), BorderLayout.CENTER);
		add(createSouth(), BorderLayout.SOUTH);

		setDefaultCloseOperation(DISPOSE_ON_CLOSE);
		setPreferredSize(new Dimension(960, 600));
		GUIHelper.installEscapeToClose(this);
		pack();
		setLocationRelativeTo(owner);

		controller.inbox().addListener(refresh);
		refresh();
		if(tableModel.getRowCount() > 0)
			table.setRowSelectionInterval(0, 0);
	}


	@Override
	public void dispose(){
		controller.inbox().removeListener(refresh);
		super.dispose();
	}

	/** Opens the dialog over the window. */
	public static void show(final Window owner, final Supplier<FLEFModel> liveModel){
		new ProposalsDialog(owner, ProposalsController.shared(), liveModel).setVisible(true);
	}


	private JPanel createNorth(){
		final JPanel north = new JPanel(new BorderLayout());
		north.setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));
		north.add(new JLabel(I18N.t("proposals.hint")), BorderLayout.NORTH);
		return north;
	}

	private JSplitPane createCenter(){
		table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		table.setRowHeight(22);
		table.setFillsViewportHeight(true);
		table.getTableHeader().setReorderingAllowed(false);
		for(int column = 0; column < WIDTHS.length; column ++)
			table.getColumnModel().getColumn(column).setPreferredWidth(WIDTHS[column]);
		table.getSelectionModel().addListSelectionListener(e -> {
			if(!e.getValueIsAdjusting())
				showDetail();
		});
		table.addMouseListener(new MouseAdapter(){
			@Override
			public void mousePressed(final MouseEvent e){
				if(e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e))
					accept();
			}
		});

		detail.setEditable(false);
		detail.setLineWrap(true);
		detail.setWrapStyleWord(true);
		detail.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
		final JScrollPane detailScroll = new JScrollPane(detail);
		detailScroll.setBorder(BorderFactory.createTitledBorder(I18N.t("proposals.detail")));

		final JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(table), detailScroll);
		split.setResizeWeight(0.55);
		split.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
		return split;
	}

	private JPanel createSouth(){
		acceptButton.addActionListener(e -> accept());
		discardButton.addActionListener(e -> discard());
		getRootPane().setDefaultButton(acceptButton);

		final JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
		buttons.add(discardButton);
		buttons.add(acceptButton);

		final JPanel south = new JPanel(new BorderLayout(8, 0));
		south.setBorder(BorderFactory.createEmptyBorder(0, 8, 2, 4));
		south.add(status, BorderLayout.CENTER);
		south.add(buttons, BorderLayout.EAST);
		return south;
	}


	/** @return	The proposal selected, {@code null} if none. */
	private Proposal selected(){
		final int row = table.getSelectedRow();
		return (row >= 0 && row < tableModel.getRowCount()? tableModel.proposals.get(row): null);
	}

	private void refresh(){
		final Proposal before = selected();
		tableModel.set(controller.inbox().pending());
		status.setText(I18N.tf("proposals.status", tableModel.getRowCount()));
		if(before != null)
			for(int row = 0; row < tableModel.proposals.size(); row ++)
				if(tableModel.proposals.get(row).id().equals(before.id())){
					table.setRowSelectionInterval(row, row);

					break;
				}
		if(table.getSelectedRow() < 0 && tableModel.getRowCount() > 0)
			table.setRowSelectionInterval(0, 0);
		showDetail();
	}

	private void showDetail(){
		final Proposal proposal = selected();
		acceptButton.setEnabled(proposal != null);
		discardButton.setEnabled(proposal != null);
		if(proposal == null){
			detail.setText("");
			return;
		}

		detail.setText(I18N.tf("proposals.detail.text", proposal.title(), proposal.rationale(), proposal.text(), proposal.origin()));
		detail.setCaretPosition(0);
	}

	private void accept(){
		final Proposal proposal = selected();
		final FLEFModel model = liveModel.get();
		if(proposal == null || model == null)
			return;

		//the editor opens over this window; if the user confirms it, the proposal is done with
		if(ProposalAcceptor.accept(this, model, proposal))
			controller.inbox().remove(proposal.id());
	}

	private void discard(){
		final Proposal proposal = selected();
		if(proposal != null)
			controller.inbox().remove(proposal.id());
	}


	private static final class ProposalTableModel extends AbstractTableModel{

		private List<Proposal> proposals = new ArrayList<>();


		void set(final List<Proposal> list){
			proposals = new ArrayList<>(list);
			fireTableDataChanged();
		}

		@Override
		public int getRowCount(){
			return proposals.size();
		}

		@Override
		public int getColumnCount(){
			return COLUMNS.length;
		}

		@Override
		public String getColumnName(final int column){
			return I18N.t(COLUMNS[column]);
		}

		@Override
		public Object getValueAt(final int row, final int column){
			final Proposal proposal = proposals.get(row);
			return switch(column){
				case 0 -> I18N.t("proposals.kind." + proposal.kind().name().toLowerCase(Locale.ROOT));
				case 1 -> proposal.title();
				case 2 -> String.join(", ", proposal.recordIds());
				case 3 -> proposal.origin();
				case 4 -> WHEN.format(proposal.created());
				default -> WHEN.format(proposal.expires());
			};
		}

	}

}
