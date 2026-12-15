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
package io.github.mtrevisan.familylegacy.ui.tools.files.exportation;

import io.github.mtrevisan.familylegacy.exporter.ExportOptions;
import io.github.mtrevisan.familylegacy.exporter.ExportPreparer;
import io.github.mtrevisan.familylegacy.exporter.ExportReport;
import io.github.mtrevisan.familylegacy.exporter.FileExporter;
import io.github.mtrevisan.familylegacy.exporter.FileExporters;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContext;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolOperation;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import io.github.mtrevisan.familylegacy.ui.helpers.PluginAvailability;
import io.github.mtrevisan.familylegacy.ui.helpers.ProgressDialog;
import io.github.mtrevisan.familylegacy.ui.helpers.SavedFileNotice;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.Window;
import java.io.File;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;


/**
 * Exports the current model with a {@link FileExporter} (a plugin): it asks what to export (see {@link ExportOptionsDialog}) and where,
 * writes the file in the background and, at the end, shows how much of each kind of record the format could keep.
 * <p>
 * It never changes the open document. FLEF stays the lossless format: the other ones are best-effort.
 */
public final class ExportFileTool implements ToolOperation{

	private static final Logger LOGGER = LoggerFactory.getLogger(ExportFileTool.class);


	private final FileExporter exporter;
	/** The format that is known but whose plugin is not installed (then {@link #exporter} is {@code null}). */
	private final FileExporters.Known missing;


	public ExportFileTool(final FileExporter exporter){
		this.exporter = exporter;
		missing = null;
	}

	/** A menu entry for a format whose plugin jar is not installed: disabled, and it says which jar is missing. */
	public ExportFileTool(final FileExporters.Known missing){
		exporter = null;
		this.missing = missing;
	}


	@Override
	public String getName(){
		return (exporter != null? exporter.menuLabel(): I18N.t(missing.labelKey()));
	}

	@Override
	public String getTooltip(){
		return (exporter != null? null: PluginAvailability.missingTooltip(I18N.t(missing.labelKey())));
	}

	@Override
	public boolean isEnabled(final ToolContext context){
		return (exporter != null && context != null && context.hasAnyRecords());
	}

	@Override
	public void run(final ToolContext context){
		final ExportOptions options = ExportOptionsDialog.ask(context.owner(), exporter, context.model(), context.selectedEntityId(),
			context.documentPath());
		if(options == null)
			return;

		final JFileChooser chooser = new JFileChooser();
		chooser.setDialogTitle(exporter.dialogTitle());
		chooser.setFileFilter(new FileNameExtensionFilter(exporter.fileDescription(), exporter.fileExtension()));
		if(chooser.showSaveDialog(context.owner()) != JFileChooser.APPROVE_OPTION)
			return;

		File chosen = chooser.getSelectedFile();
		if(!Strings.CI.endsWith(chosen.getName(), "." + exporter.fileExtension()))
			chosen = new File(chosen.getParentFile(), chosen.getName() + "." + exporter.fileExtension());
		final File target = chosen;
		if(target.exists()){
			final int confirm = MessageDialogs.confirm(context.owner(), I18N.t("confirmation.overwrite.export.message"),
				I18N.t("confirmation.overwrite.export.title"), JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
			if(confirm != JOptionPane.YES_OPTION)
				return;
		}

		final Window owner = (context.owner() instanceof Window w? w: SwingUtilities.getWindowAncestor(context.owner()));
		final ProgressDialog progress = new ProgressDialog(owner, exporter.dialogTitle(), I18N.tf("export.progress", target.getName()));
		final ExportPreparer.Prepared[] prepared = new ExportPreparer.Prepared[1];
		//what the worker reads is the copy that nobody changes, not the model that the user edits
		final FLEFModel reading = context.readOnlyModel();

		final SwingWorker<ExportReport, Void> worker = new SwingWorker<>(){
			@Override
			protected ExportReport doInBackground() throws Exception{
				//the records and the data reserved by the privacy policy are not distributed, and the scope is applied, before the format sees them
				prepared[0] = ExportPreparer.prepare(reading, options);
				return exporter.export(prepared[0].model(), target.toPath(), options, (percent, text) -> {
						progress.checkCancelled();
						progress.update(percent, text);
					});
			}

			@Override
			protected void done(){
				progress.close();
				try{
					final ExportReport report = get();
					report.omittedByPrivacy(prepared[0].omittedRecords(), prepared[0].omittedNodes());
					SavedFileNotice.show(context.owner(), I18N.t("export.summary.title"),
						I18N.tf("dialog.export.flef.saved", target.getAbsolutePath()) + StringUtils.LF + StringUtils.LF + report.text(), target);
				}
				catch(final InterruptedException ie){
					Thread.currentThread()
						.interrupt();
				}
				catch(final ExecutionException ee){
					LOGGER.error("Export to {} failed", target, ee);
					final Throwable cause = (ee.getCause() != null? ee.getCause(): ee);
					//abandoned by the user (ESC): nothing was written, nothing to tell
					if(cause instanceof CancellationException)
						return;
					MessageDialogs.show(context.owner(), I18N.l("dialog.export.flef.error.message") + StringUtils.LF + cause.getMessage(),
						I18N.t("dialog.export.flef.error.title"), JOptionPane.ERROR_MESSAGE);
				}
			}
		};
		//the write is stopped at its next step, and the temporary file removed (ending with a CancellationException)
		progress.onCancel(() -> {});
		worker.execute();
		//modal: it blocks the caller until done() disposes the dialog
		progress.setVisible(true);
	}

}
