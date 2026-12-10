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
import io.github.mtrevisan.familylegacy.importer.ImportIssue;
import io.github.mtrevisan.familylegacy.importer.ImportReport;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.SortableTable;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import io.github.mtrevisan.familylegacy.ui.helpers.SavedFileNotice;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Map;


/**
 * Shows, after an import, the important information that could not be kept (see {@link ImportReport}): a summary by reason and the list
 * of the items. The whole list can be copied or saved as plain text.
 */
public final class ImportReportDialog extends JDialog{

	private final ImportReport report;


	private ImportReportDialog(final Window owner, final ImportReport report, final File savedFile, final String source,
			final String date, final Runnable detectDuplicates){
		super(owner, I18N.t("dialog.import.report.title"), ModalityType.APPLICATION_MODAL);

		GUIHelper.installEscapeToClose(this);

		this.report = report;

		//where the new file is goes first: the import has no other notice
		final String saved = (savedFile != null
			? escapeHtml(I18N.tf("dialog.import.report.saved", savedFile.getAbsolutePath())) + "<br><br>"
			: StringUtils.EMPTY)
			+ (StringUtils.isNotBlank(source)
			? escapeHtml(I18N.tf("dialog.import.report.from", source, Strings.CS.replace(StringUtils.defaultString(date), "T", StringUtils.SPACE)))
				+ "<br><br>"
			: StringUtils.EMPTY);
		final JLabel intro = new JLabel("<html><body style='width: 560px'>" + saved + escapeHtml(I18N.t("dialog.import.report.intro"))
			+ "</body></html>");
		intro.setBorder(BorderFactory.createEmptyBorder(8, 8, 4, 8));

		final DefaultTableModel summaryModel = readOnlyModel(new Class<?>[]{String.class, Integer.class},
			I18N.t("dialog.import.report.column.reason"), I18N.t("dialog.import.report.column.count"));
		for(final Map.Entry<String, Integer> entry : report.countsByReason().entrySet())
			summaryModel.addRow(new Object[]{I18N.t(entry.getKey()), entry.getValue()});
		final JTable summary = new SortableTable(summaryModel);
		summary.setAutoCreateRowSorter(true);
		summary.getColumnModel()
			.getColumn(1)
			.setMaxWidth(80);
		final JScrollPane summaryScroll = new JScrollPane(summary);
		summaryScroll.setBorder(BorderFactory.createTitledBorder(I18N.t("dialog.import.report.summary")));
		summaryScroll.setPreferredSize(new Dimension(640, 150));

		final DefaultTableModel detailModel = readOnlyModel(new Class<?>[]{String.class, String.class, String.class},
			I18N.t("dialog.import.report.column.reason"), I18N.t("dialog.import.report.column.item"),
			I18N.t("dialog.import.report.column.where"));
		for(final ImportIssue issue : report.issues())
			detailModel.addRow(new Object[]{I18N.t(issue.reasonKey()), issue.item(), issue.where()});
		//a long item or place is cut by the column: the tooltip shows it whole
		final JScrollPane detailScroll = getDetailScroll(detailModel);
		detailScroll.setBorder(BorderFactory.createTitledBorder(I18N.t("dialog.import.report.details")));
		detailScroll.setPreferredSize(new Dimension(640, 260));

		final JPanel center = new JPanel(new BorderLayout(4, 4));
		center.add(summaryScroll, BorderLayout.NORTH);
		center.add(detailScroll, BorderLayout.CENTER);
		if(report.overflow() > 0)
			center.add(new JLabel(I18N.tf("dialog.import.report.overflow", report.overflow())), BorderLayout.SOUTH);
		center.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));

		final JButton copy = new JButton(I18N.t("dialog.import.report.copy"));
		copy.addActionListener(e -> {
			final StringSelection selection = new StringSelection(toText(report));
			Toolkit.getDefaultToolkit()
				.getSystemClipboard()
				.setContents(selection, selection);
		});
		final JButton save = new JButton(I18N.t("dialog.import.report.save"));
		save.addActionListener(e -> saveAsText());

		final JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING));
		buttons.add(copy);
		buttons.add(save);
		//the natural next step of an import: the same people may have come from more than one place
		if(detectDuplicates != null){
			final JButton duplicates = new JButton(I18N.t("dialog.import.report.detect_duplicates"));
			duplicates.addActionListener(e -> {
				dispose();
				detectDuplicates.run();
			});
			buttons.add(duplicates);
		}

		setLayout(new BorderLayout(4, 4));
		add(intro, BorderLayout.NORTH);
		add(center, BorderLayout.CENTER);
		add(buttons, BorderLayout.SOUTH);

		pack();
		setLocationRelativeTo(owner);
	}

	private JScrollPane getDetailScroll(final DefaultTableModel detailModel){
		final JTable details = new SortableTable(detailModel){
			@Override
			public String getToolTipText(final MouseEvent event){
				final int row = rowAtPoint(event.getPoint());
				final int column = columnAtPoint(event.getPoint());
				if(row < 0 || column < 0)
					return null;

				final Object value = getValueAt(row, column);
				return (value != null && !value.toString().isEmpty()? "<html><body style='width: 400px'>" + escapeHtml(value.toString())
					+ "</body></html>": null);
			}
		};
		details.setAutoCreateRowSorter(true);
		return new JScrollPane(details);
	}


	/**
	 * Shows the (modal) dialog, that tells where the new file is. If the report is empty there is nothing to list, and only the place of
	 * the file is told.
	 *
	 * @param savedFile	The FLEF file the import was written to.
	 */
	public static void show(final Window owner, final ImportReport report, final File savedFile, final Runnable detectDuplicates){
		show(owner, report, savedFile, null, null, detectDuplicates);
	}

	/**
	 * The same, for a report that is read again: it also says what the import was and when.
	 *
	 * @param source	The name of the file that was imported (may be {@code null}).
	 * @param date	When the import was made (may be {@code null}).
	 * @param detectDuplicates	What the <em>Detect Duplicates...</em> button does (the button is not shown if it is {@code null}).
	 */
	public static void show(final Window owner, final ImportReport report, final File savedFile, final String source, final String date,
			final Runnable detectDuplicates){
		if(report.isEmpty()){
			SavedFileNotice.show(owner, I18N.t("dialog.import.report.title"),
				I18N.tf("dialog.file.saved", savedFile.getAbsolutePath()), savedFile);

			return;
		}

		new ImportReportDialog(owner, report, savedFile, source, date, detectDuplicates).setVisible(true);
	}

	/** Builds the dialog without showing it (for tests). */
	static ImportReportDialog create(final Window owner, final ImportReport report){
		return new ImportReportDialog(owner, report, null, null, null, null);
	}


	/** @return	The whole report as plain text: a header, then one line per issue ({@code reason<TAB>item<TAB>where}). */
	static String toText(final ImportReport report){
		final StringBuilder sb = new StringBuilder(I18N.t("dialog.import.report.text.header")).append(StringUtils.LF);
		for(final ImportIssue issue : report.issues())
			sb.append(I18N.t(issue.reasonKey())).append('\t').append(issue.item()).append('\t').append(issue.where())
				.append(StringUtils.LF);
		if(report.overflow() > 0)
			sb.append(I18N.tf("dialog.import.report.text.overflow", report.overflow())).append(StringUtils.LF);
		return sb.toString();
	}

	private void saveAsText(){
		final JFileChooser chooser = new JFileChooser();
		chooser.setDialogTitle(I18N.t("dialog.import.report.save"));
		chooser.setSelectedFile(new File("import-report.txt"));
		if(chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION)
			return;

		try{
			Files.writeString(chooser.getSelectedFile().toPath(), toText(report), StandardCharsets.UTF_8);
			SavedFileNotice.show(this, I18N.t("dialog.import.report.title"),
				I18N.tf("dialog.file.saved", chooser.getSelectedFile().getAbsolutePath()), chooser.getSelectedFile());
		}
		catch(final IOException ioe){
			MessageDialogs.show(this, I18N.t("dialog.import.report.save.error") + StringUtils.LF + ioe.getMessage(),
				I18N.t("dialog.import.report.title"), JOptionPane.ERROR_MESSAGE);
		}
	}

	private static DefaultTableModel readOnlyModel(final Class<?>[] columnClasses, final String... columns){
		return new DefaultTableModel(columns, 0){
			@Override
			public boolean isCellEditable(final int row, final int column){
				return false;
			}

			@Override
			public Class<?> getColumnClass(final int column){
				return columnClasses[column];
			}
		};
	}

	private static String escapeHtml(final String text){
		return StringUtils.replaceEach(text, new String[]{"&", "<", ">"}, new String[]{"&amp;", "&lt;", "&gt;"});
	}

}
