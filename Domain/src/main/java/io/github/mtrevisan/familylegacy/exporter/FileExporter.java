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
package io.github.mtrevisan.familylegacy.exporter;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;

import java.io.IOException;
import java.nio.file.Path;


/**
 * The writer of a file format of another genealogy program, that converts a FLEF model into it (the SPI of the exporters).
 * <p>
 * The formats are found as {@link java.util.ServiceLoader} providers (see {@link FileExporters}): each one is a plugin, a jar
 * {@code exporter-<pluginId>.jar} in the {@code plugins} directory, so that a format is offered only if its jar is there. An exporter only
 * <em>writes</em>: it never touches the model, and it is given the model already reduced to what the user chose to export (see
 * {@link ExportPreparer}); the formats are an exchange, not a copy, so what they cannot hold is reported, never dropped silently.
 * </p>
 */
public interface FileExporter{

	/** Told how far the writing is. */
	@FunctionalInterface
	interface ProgressListener{

		/**
		 * @param percent  0-100, or a negative value for a step that has no measure
		 * @param message  short description of the current step
		 */
		void onProgress(int percent, String message);

	}


	/** @return	What identifies the format: {@code "gedcom551"}, {@code "gedcom7"}, {@code "gramps"}. */
	String id();

	/** @return	What names the jar of the plugin ({@code exporter-<pluginId>.jar}): a plugin may give more than one format. */
	String pluginId();

	/** @return	The (localized) name of the format, for the menu. */
	String menuLabel();

	/** @return	The (localized) title of the dialogs of the export. */
	String dialogTitle();

	/** @return	The (localized) description of the files of the format, for the file chooser. */
	String fileDescription();

	/** @return	The extension of the files of the format, without the dot and in lower case. */
	String fileExtension();

	/**
	 * Writes the model. It can take long: call it away from the event dispatch thread.
	 *
	 * @param model	The model to write, already reduced by the privacy policy and the scope.
	 * @param target	The file to write.
	 * @param options	What the user chose (the media and the level of the sources are the exporter's to apply).
	 * @param progress	Told how far the writing is.
	 * @return	What was written and what was not.
	 * @throws IOException	If the file cannot be written.
	 */
	ExportReport export(FLEFModel model, Path target, ExportOptions options, ProgressListener progress) throws IOException;

}
