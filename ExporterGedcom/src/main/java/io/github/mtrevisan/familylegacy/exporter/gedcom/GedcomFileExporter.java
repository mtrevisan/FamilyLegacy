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
package io.github.mtrevisan.familylegacy.exporter.gedcom;

import io.github.mtrevisan.familylegacy.exporter.ExportOptions;
import io.github.mtrevisan.familylegacy.exporter.ExportReport;
import io.github.mtrevisan.familylegacy.exporter.FileExporter;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.util.AtomicFileWriter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;


/** The exporter to GEDCOM files: the two versions only differ in the way the model is written (see {@link GedcomExport}). */
abstract class GedcomFileExporter implements FileExporter{

	private final boolean version7;


	GedcomFileExporter(final boolean version7){
		this.version7 = version7;
	}


	@Override
	public String pluginId(){
		return "gedcom";
	}

	@Override
	public String dialogTitle(){
		return I18N.tf("export.dialog.title", menuLabel());
	}

	@Override
	public String fileDescription(){
		return I18N.t("export.files.gedcom");
	}

	@Override
	public String fileExtension(){
		return "ged";
	}

	@Override
	public ExportReport export(final FLEFModel model, final Path target, final ExportOptions options, final ProgressListener progress)
			throws IOException{
		final ExportReport[] report = new ExportReport[1];
		AtomicFileWriter.write(target, StandardCharsets.UTF_8,
			writer -> report[0] = new GedcomExport(model, options, new GedcomWriter(writer, version7), version7, progress).write());
		return report[0];
	}

}
