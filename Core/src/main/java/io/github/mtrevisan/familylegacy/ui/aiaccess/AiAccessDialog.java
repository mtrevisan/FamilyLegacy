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

import io.github.mtrevisan.familylegacy.externalcontext.ExternalAccessCall;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;


/**
 * The access of the AI programs to the file: switch it on or off, the port, the token, whether the free text may go, how to connect Claude
 * Code and Claude Desktop, and the log of what the programs asked. The access is off until the user turns it on here, and what the
 * programs can do is only to read.
 */
public final class AiAccessDialog extends JDialog{

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());
	private static final int[] COLUMN_WIDTHS = {80, 190, 230, 300, 60};


	private final AiAccessController controller;
	private final Runnable refresh = () -> SwingUtilities.invokeLater(this::refresh);

	private final JCheckBox enableBox = new JCheckBox(I18N.t("ai_access.enable"));
	private final JSpinner portSpinner = new JSpinner(new SpinnerNumberModel(AiAccessController.DEFAULT_PORT, 0, 65535, 1));
	private final JCheckBox freeTextBox = new JCheckBox(I18N.t("ai_access.free_text"));
	private final JTextField tokenField = new JTextField();
	private final JTextArea connection = new JTextArea();
	private final JLabel status = new JLabel();
	private final LogModel logModel = new LogModel();
	private boolean refreshing;


	/**
	 * @param owner	The window the dialog belongs to.
	 * @param controller	The access it controls.
	 */
	public AiAccessDialog(final Window owner, final AiAccessController controller){
		super(owner, I18N.t("ai_access.title"), ModalityType.MODELESS);

		this.controller = controller;

		setLayout(new BorderLayout(6, 6));
		add(createNorth(), BorderLayout.NORTH);
		add(createCenter(), BorderLayout.CENTER);
		add(createSouth(), BorderLayout.SOUTH);

		enableBox.addActionListener(e -> toggle());
		portSpinner.addChangeListener(e -> changePort());
		freeTextBox.addActionListener(e -> changeFreeText());

		setDefaultCloseOperation(DISPOSE_ON_CLOSE);
		setPreferredSize(new Dimension(920, 640));
		GUIHelper.installEscapeToClose(this);
		pack();
		setLocationRelativeTo(owner);

		controller.addListener(refresh);
		refresh();
	}


	@Override
	public void dispose(){
		controller.removeListener(refresh);
		super.dispose();
	}

	/** Opens the dialog over the window. */
	public static void show(final Window owner){
		new AiAccessDialog(owner, AiAccessController.shared()).setVisible(true);
	}


	private JPanel createNorth(){
		final JPanel north = new JPanel(new BorderLayout(0, 6));
		north.setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));
		final JTextArea hint = new JTextArea(I18N.t("ai_access.hint"));
		hint.setEditable(false);
		hint.setOpaque(false);
		hint.setLineWrap(true);
		hint.setWrapStyleWord(true);
		north.add(hint, BorderLayout.NORTH);

		final JPanel options = new JPanel(new GridBagLayout());
		final GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(2, 2, 2, 8);
		c.anchor = GridBagConstraints.WEST;
		c.gridx = 0;
		c.gridy = 0;
		c.gridwidth = 3;
		options.add(enableBox, c);
		c.gridy = 1;
		options.add(freeTextBox, c);
		c.gridy = 2;
		c.gridwidth = 1;
		options.add(new JLabel(I18N.t("ai_access.port")), c);
		c.gridx = 1;
		options.add(portSpinner, c);
		c.gridx = 0;
		c.gridy = 3;
		options.add(new JLabel(I18N.t("ai_access.token")), c);
		c.gridx = 1;
		c.gridwidth = 2;
		c.fill = GridBagConstraints.HORIZONTAL;
		c.weightx = 1.;
		tokenField.setEditable(false);
		tokenField.setToolTipText(I18N.t("ai_access.token.hint"));
		options.add(tokenField, c);
		north.add(options, BorderLayout.CENTER);
		return north;
	}

	private JPanel createCenter(){
		connection.setEditable(false);
		connection.setLineWrap(true);
		connection.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
		final JScrollPane connectionScroll = new JScrollPane(connection);
		connectionScroll.setBorder(BorderFactory.createTitledBorder(I18N.t("ai_access.configuration")));
		connectionScroll.setPreferredSize(new Dimension(100, 170));

		final JTable table = new JTable(logModel);
		table.setRowHeight(22);
		table.setFillsViewportHeight(true);
		for(int column = 0; column < COLUMN_WIDTHS.length; column ++)
			table.getColumnModel().getColumn(column).setPreferredWidth(COLUMN_WIDTHS[column]);
		final JScrollPane logScroll = new JScrollPane(table);
		logScroll.setBorder(BorderFactory.createTitledBorder(I18N.t("ai_access.log")));

		final JPanel center = new JPanel(new BorderLayout(0, 6));
		center.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
		center.add(connectionScroll, BorderLayout.NORTH);
		center.add(logScroll, BorderLayout.CENTER);
		return center;
	}

	private JPanel createSouth(){
		final JButton copyToken = new JButton(I18N.t("ai_access.copy_token"));
		copyToken.addActionListener(e -> copy(controller.token()));
		final JButton regenerate = new JButton(I18N.t("ai_access.regenerate"));
		regenerate.addActionListener(e -> regenerate());
		final JButton copyCode = new JButton(I18N.t("ai_access.copy_code"));
		copyCode.addActionListener(e -> copy(controller.claudeCodeCommand()));
		final JButton copyDesktop = new JButton(I18N.t("ai_access.copy_desktop"));
		copyDesktop.addActionListener(e -> {
			final String configuration = controller.clientConfiguration();
			if(configuration != null)
				copy(configuration);
		});
		final JButton clear = new JButton(I18N.t("ai_access.clear_log"));
		clear.addActionListener(e -> controller.clearLog());

		final JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
		buttons.add(clear);
		buttons.add(copyToken);
		buttons.add(regenerate);
		buttons.add(copyCode);
		buttons.add(copyDesktop);

		final JPanel south = new JPanel(new BorderLayout(8, 0));
		south.setBorder(BorderFactory.createEmptyBorder(0, 8, 2, 4));
		south.add(status, BorderLayout.CENTER);
		south.add(buttons, BorderLayout.EAST);
		return south;
	}


	private void refresh(){
		refreshing = true;
		try{
			enableBox.setSelected(controller.isRunning());
			portSpinner.setValue(controller.port());
			freeTextBox.setSelected(controller.allowsFreeText());
			tokenField.setText(controller.token());
			final String configuration = controller.clientConfiguration();
			connection.setText(I18N.tf("ai_access.connect", controller.endpoint(), controller.claudeCodeCommand(),
				(configuration != null? configuration: I18N.t("ai_access.no_launcher"))));
			connection.setCaretPosition(0);
			status.setText(controller.isRunning()
				? I18N.tf("ai_access.status.on", controller.protocol(), controller.endpoint(), controller.calls())
				: I18N.t("ai_access.status.off"));
			logModel.set(controller.log());
		}
		finally{
			refreshing = false;
		}
	}

	private void toggle(){
		if(refreshing)
			return;

		try{
			if(enableBox.isSelected())
				controller.start();
			else
				controller.stop();
		}
		catch(final IOException | RuntimeException e){
			fail(e);
		}
		refresh();
	}

	private void changePort(){
		if(refreshing)
			return;

		try{
			controller.setPort((Integer)portSpinner.getValue());
		}
		catch(final IOException | RuntimeException e){
			fail(e);
		}
		refresh();
	}

	private void changeFreeText(){
		if(refreshing)
			return;

		try{
			controller.setAllowsFreeText(freeTextBox.isSelected());
		}
		catch(final IOException | RuntimeException e){
			fail(e);
		}
		refresh();
	}

	private void regenerate(){
		try{
			controller.regenerateToken();
		}
		catch(final IOException | RuntimeException e){
			fail(e);
		}
		refresh();
	}

	private void fail(final Exception e){
		MessageDialogs.show(this, I18N.tf("ai_access.failed", e.getMessage()), I18N.t("ai_access.title"), JOptionPane.WARNING_MESSAGE);
	}

	private void copy(final String text){
		try{
			Toolkit.getDefaultToolkit().getSystemClipboard()
				.setContents(new StringSelection(text), null);
			status.setText(I18N.t("ai_access.copied"));
		}
		catch(final IllegalStateException e){
			//the clipboard is in use by another program: the user may try again
			status.setText(I18N.t("ai_access.copy_failed"));
		}
	}


	/** The calls, newest first. */
	private static final class LogModel extends AbstractTableModel{

		private static final String[] COLUMNS = {"ai_access.column.time", "ai_access.column.tool", "ai_access.column.records",
			"ai_access.column.result", "ai_access.column.millis"};

		private List<ExternalAccessCall> calls = List.of();


		void set(final List<ExternalAccessCall> log){
			final List<ExternalAccessCall> reversed = new ArrayList<>(log);
			java.util.Collections.reverse(reversed);
			calls = reversed;
			fireTableDataChanged();
		}

		@Override
		public int getRowCount(){
			return calls.size();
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
			final ExternalAccessCall call = calls.get(row);
			return switch(column){
				case 0 -> TIME.format(call.time());
				case 1 -> call.tool();
				case 2 -> String.join(", ", call.recordIds());
				case 3 -> (call.ok()? I18N.t("ai_access.result.ok"): call.message());
				default -> call.millis();
			};
		}

	}

}
