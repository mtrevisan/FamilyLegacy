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

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.FLEFWriter;
import io.github.mtrevisan.familylegacy.io.FlefFiles;
import io.github.mtrevisan.familylegacy.privacy.PrivacyExporter;
import io.github.mtrevisan.familylegacy.privacy.PrivacyPolicy;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContext;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolOperation;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import io.github.mtrevisan.familylegacy.ui.helpers.SavedFileNotice;
import org.apache.commons.lang3.StringUtils;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.io.File;
import java.io.IOException;
import java.util.Locale;


/**
 * Exports the current model to a FLEF file.
 * <p>
 * The export is a model-level operation: it serializes the current
 * model and writes it to the chosen file. It does not change the
 * current document, so the user can export a snapshot of their work
 * without committing it as the active file.
 */
public final class ExportFlefTool implements ToolOperation{

	@Override
	public String getName(){
		return I18N.t("menu.file.export.flef");
	}

	@Override
	public boolean isEnabled(final ToolContext context){
		return (context != null && context.hasAnyRecords());
	}

	@Override
	public void run(final ToolContext context){
		final PrivacyPolicy policy = askPrivacyPolicy(context);
		if(policy == null)
			return;

		final JFileChooser chooser = new JFileChooser();
		chooser.setDialogTitle(I18N.t("dialog.export_flef.title"));
		chooser.setAcceptAllFileFilterUsed(false);
		final FileNameExtensionFilter plainFilter = new FileNameExtensionFilter(I18N.t("text.file_filter.flef"), FlefFiles.EXTENSION);
		final FileNameExtensionFilter packedFilter = new FileNameExtensionFilter(I18N.t("text.file_filter.flefz"), FlefFiles.COMPRESSED_EXTENSION);
		chooser.addChoosableFileFilter(plainFilter);
		chooser.addChoosableFileFilter(packedFilter);
		chooser.setFileFilter(plainFilter);
		if(chooser.showSaveDialog(context.owner()) != JFileChooser.APPROVE_OPTION)
			return;

		File target = chooser.getSelectedFile();
		if(!FlefFiles.isFlefName(target.getName()))
			target = new File(target.getParentFile(),
				target.getName() + "." + (chooser.getFileFilter() == packedFilter? FlefFiles.COMPRESSED_EXTENSION: FlefFiles.EXTENSION));

		if(target.exists()){
			final int confirm = MessageDialogs.confirm(context.owner(),
				I18N.t("confirmation.overwrite.export.message"),
				I18N.t("confirmation.overwrite.export.title"),
				JOptionPane.YES_NO_OPTION,
				JOptionPane.WARNING_MESSAGE);
			if(confirm != JOptionPane.YES_OPTION)
				return;
		}

		try{
			//the records and the data reserved by the privacy policy are not distributed
			//(written as it is filtered: the filtered copy of the model is not held in memory)
			final PrivacyExporter.Summary[] summary = new PrivacyExporter.Summary[1];
			FlefFiles.write(target.toPath(),
				writer -> summary[0] = PrivacyExporter.write(context.model(), policy, FLEFWriter.create(), writer));
			final PrivacyExporter.Summary result = summary[0];

			//the file is saved: where it is, with the button to open its directory (and what the privacy policy left out, if anything)
			if(result.omittedRecords() > 0 || result.omittedNodes() > 0)
				SavedFileNotice.show(context.owner(), I18N.t("dialog.export.flef.omitted.title"),
					I18N.tf("dialog.export.flef.omitted.message", result.omittedRecords(), result.omittedNodes()) + StringUtils.LF
						+ target.getAbsolutePath(), target);
			else
				SavedFileNotice.show(context.owner(), I18N.t("dialog.export.flef.title"),
					I18N.tf("dialog.export.flef.saved", target.getAbsolutePath()), target);
		}
		catch(final IOException ex){
			MessageDialogs.show(context.owner(),
				I18N.l("dialog.export.flef.error.message") + StringUtils.LF + ex.getMessage(), I18N.t("dialog.export.flef.error.title"), JOptionPane.ERROR_MESSAGE);
		}
	}

	/** Asks the privacy policy of the exported file; the current policy is proposed. {@code null} if cancelled. */
	private static PrivacyPolicy askPrivacyPolicy(final ToolContext context){
		final PrivacyPolicy[] policies = PrivacyPolicy.values();
		final String[] labels = new String[policies.length];
		for(int i = 0; i < policies.length; i ++)
			labels[i] = I18N.t("menu.view.privacy." + policies[i].name().toLowerCase(Locale.ROOT));

		final Object choice = MessageDialogs.choose(context.owner(), I18N.l("dialog.export.flef.privacy.prompt"),
			I18N.t("dialog.export.flef.title"), labels, labels[PrivacyService.policy().ordinal()]);
		if(choice == null)
			return null;

		for(int i = 0; i < labels.length; i ++)
			if(labels[i].equals(choice))
				return policies[i];
		return null;
	}

}
