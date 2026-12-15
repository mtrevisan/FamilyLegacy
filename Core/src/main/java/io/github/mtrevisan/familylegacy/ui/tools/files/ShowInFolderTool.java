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
package io.github.mtrevisan.familylegacy.ui.tools.files;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContext;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolOperation;
import io.github.mtrevisan.familylegacy.ui.helpers.ExistenceCache;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;

import javax.swing.JOptionPane;
import java.awt.Desktop;
import java.io.File;


/** File &gt; Show in Folder: opens the folder that holds the file of the open document, with the file selected where possible. */
public final class ShowInFolderTool implements ToolOperation{

	@Override
	public String getName(){
		return I18N.t("menu.file.show_in_folder");
	}

	/** Enabled only when the document has a file on the disk (a new, unnamed document has none yet). */
	@Override
	public boolean isEnabled(final ToolContext context){
		//(not at every change of the document: on a network disk each question stalls the window)
		return (context != null && context.documentPath() != null
			&& ExistenceCache.exists("file|" + context.documentPath(), () -> existingFile(context.documentPath()) != null));
	}

	@Override
	public void run(final ToolContext context){
		if(context == null)
			return;

		final File file = existingFile(context.documentPath());
		if(file == null)
			return;

		final File folder = file.getAbsoluteFile().getParentFile();
		try{
			if(!Desktop.isDesktopSupported()){
				//the folder cannot be opened from here: at least the user is told where it is
				MessageDialogs.show(context.owner(), I18N.tf("message.file_folder.unsupported", folder),
					I18N.t("error.title"), JOptionPane.INFORMATION_MESSAGE);

				return;
			}

			final Desktop desktop = Desktop.getDesktop();
			if(desktop.isSupported(Desktop.Action.BROWSE_FILE_DIR))
				desktop.browseFileDirectory(file.getAbsoluteFile());
			else if(desktop.isSupported(Desktop.Action.OPEN))
				desktop.open(folder);
			else
				MessageDialogs.show(context.owner(), I18N.tf("message.file_folder.unsupported", folder),
					I18N.t("error.title"), JOptionPane.INFORMATION_MESSAGE);
		}
		catch(final Exception ex){
			MessageDialogs.show(context.owner(),
				I18N.t("message.file_folder.open_failed") + ":\n" + ex.getMessage(),
				I18N.t("error.title"), JOptionPane.ERROR_MESSAGE);
		}
	}

	/** @return	The file of the document, or {@code null} if there is no path or the file is not on the disk. */
	static File existingFile(final String documentPath){
		if(documentPath == null || documentPath.isBlank())
			return null;

		final File file = new File(documentPath);
		return (file.isFile()? file: null);
	}

}
