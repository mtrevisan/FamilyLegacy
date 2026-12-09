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

import io.github.mtrevisan.familylegacy.exporter.FileExporter;
import io.github.mtrevisan.familylegacy.exporter.FileExporters;
import io.github.mtrevisan.familylegacy.importer.FileImporters;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolOperation;
import io.github.mtrevisan.familylegacy.ui.tools.files.exportation.ExportFileTool;
import io.github.mtrevisan.familylegacy.ui.tools.files.exportation.ExportFlefTool;
import io.github.mtrevisan.familylegacy.ui.tools.files.importation.ImportFileTool;
import io.github.mtrevisan.familylegacy.ui.tools.files.importation.ImportIntoOpenFileTool;
import io.github.mtrevisan.familylegacy.ui.tools.files.importation.LastImportReportTool;
import io.github.mtrevisan.familylegacy.ui.tools.maintenance.BackupTool;
import io.github.mtrevisan.familylegacy.ui.tools.maintenance.RestoreFromBackupTool;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;


/**
 * Static catalogue of the import and export operations exposed by the
 * {@code File} menu.
 */
public final class FileToolRegistry{

	private FileToolRegistry(){}


	public static List<ToolOperation> maintenanceTools(){
		return List.of(
			new BackupTool(),
			new RestoreFromBackupTool());
	}

	/**
	 * @return	The only entry of the import: the importers are plugins, so the ones that are installed give the formats its file chooser
	 * 	offers (it is disabled if there is none).
	 */
	public static ToolOperation importTool(){
		return new ImportFileTool(FileImporters.available());
	}

	/** @return	The entry that adds another file to the open one (FLEF, or a format of the importers that are installed). */
	public static ToolOperation importIntoTool(){
		return new ImportIntoOpenFileTool(FileImporters.available());
	}

	/** @return	The entry that opens the folder of the open file (enabled only if the document has a file on the disk). */
	public static ToolOperation showInFolderTool(){
		return new ShowInFolderTool();
	}

	/** @return	The entry that shows again the report of the import that created the open file (enabled only if there is one). */
	public static ToolOperation lastImportReportTool(){
		return new LastImportReportTool();
	}

	/**
	 * @return	FLEF (always there, it is lossless) and one entry for each format of the exporters, which are plugins: the ones that are not
	 * 	installed are shown disabled, with the jar that gives them.
	 */
	public static List<ToolOperation> exportTools(){
		final List<ToolOperation> tools = new ArrayList<>();
		tools.add(new ExportFlefTool());
		final Set<String> installed = new HashSet<>();
		for(final FileExporter exporter : FileExporters.available()){
			tools.add(new ExportFileTool(exporter));
			installed.add(exporter.id());
		}
		for(final FileExporters.Known known : FileExporters.KNOWN)
			if(!installed.contains(known.id()))
				tools.add(new ExportFileTool(known));
		return tools;
	}

}
