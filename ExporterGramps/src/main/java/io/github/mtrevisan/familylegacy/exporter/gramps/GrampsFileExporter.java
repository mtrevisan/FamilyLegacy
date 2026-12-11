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
package io.github.mtrevisan.familylegacy.exporter.gramps;

import io.github.mtrevisan.familylegacy.exporter.ExportOptions;
import io.github.mtrevisan.familylegacy.exporter.ExportReport;
import io.github.mtrevisan.familylegacy.exporter.FileExporter;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;

import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.zip.GZIPOutputStream;


/** The exporter to Gramps XML files ({@code .gramps}: an XML document compressed with gzip). */
public final class GrampsFileExporter implements FileExporter{

	@Override
	public String id(){
		return "gramps";
	}

	@Override
	public String pluginId(){
		return "gramps";
	}

	@Override
	public String menuLabel(){
		return I18N.t("export.format.gramps");
	}

	@Override
	public String dialogTitle(){
		return I18N.tf("export.dialog.title", menuLabel());
	}

	@Override
	public String fileDescription(){
		return I18N.t("export.files.gramps");
	}

	@Override
	public String fileExtension(){
		return "gramps";
	}

	@Override
	public ExportReport export(final FLEFModel model, final Path target, final ExportOptions options, final ProgressListener progress)
			throws IOException{
		try(final GrampsExport export = new GrampsExport(model, options, progress)){
			final ExportReport report = export.write();

			//written aside and moved over the target at the end: a failure does not damage an existing file
			final Path temporary = target.resolveSibling(target.getFileName() + ".tmp");
			try{
				try(final Writer out = new OutputStreamWriter(new GZIPOutputStream(Files.newOutputStream(temporary)), StandardCharsets.UTF_8)){
					export.writeTo(out);
				}
				Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
			}
			catch(final IOException | RuntimeException e){
				Files.deleteIfExists(temporary);
				throw e;
			}
			return report;
		}
	}

}
