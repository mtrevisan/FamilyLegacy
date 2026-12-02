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
package io.github.mtrevisan.familylegacy.ui.components.fields;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.MediaReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.ui.components.markdown.CitationSources;
import io.github.mtrevisan.familylegacy.ui.components.searches.service.RecordSelectionDialog;
import io.github.mtrevisan.familylegacy.ui.handlers.MediaHandler;
import io.github.mtrevisan.familylegacy.ui.handlers.SourceHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;

import java.awt.Window;
import java.nio.file.Files;
import java.nio.file.Path;


/**
 * The sources of the model, for the citations in the text of a note: the user chooses one in the dialog of the search of the sources, and the
 * citation is a link with the title of the source.
 */
public final class NoteCitationSources implements CitationSources{

	private final Window owner;
	private final FLEFModel model;


	/**
	 * @param owner	The window the dialog to choose the source is shown from.
	 * @param model	The model whose sources can be cited.
	 */
	public NoteCitationSources(final Window owner, final FLEFModel model){
		this.owner = owner;
		this.model = model;
	}


	@Override
	@SuppressWarnings("unchecked")
	public String choose(){
		final FLEFRecord[] chosen = new FLEFRecord[1];
		final RecordSelectionDialog dialog = RecordSelectionDialog.create(owner, model, (record, handler) -> chosen[0] = record,
				SourceHandler.class)
			.withTitle(I18N.t("text.markdown.citation.choose"));
		dialog.setVisible(true);
		return (chosen[0] != null? chosen[0].getId(): null);
	}

	@Override
	@SuppressWarnings("unchecked")
	public String chooseMedia(){
		final FLEFRecord[] chosen = new FLEFRecord[1];
		final RecordSelectionDialog dialog = RecordSelectionDialog.create(owner, model, (record, handler) -> chosen[0] = record,
				MediaHandler.class)
			.withTitle(I18N.t("text.markdown.image.choose_media"));
		dialog.setVisible(true);
		return (chosen[0] != null? chosen[0].getId(): null);
	}

	@Override
	public String mediaAddress(final String id){
		final FLEFRecord media = model.getRecordById(id);
		final String uri = (media != null? MediaReader.extractUri(media): null);
		if(uri == null)
			return null;

		final Path file = Path.of(uri);
		return (Files.isRegularFile(file)? file.toUri().toString(): null);
	}

	@Override
	public String label(final String id){
		final FLEFRecord source = model.getRecordById(id);
		if(source == null)
			return null;
		if(MediaReader.TYPE.equalsIgnoreCase(source.getTag())){
			final String description = FLEFRecordHelper.getChildValue(source, MediaReader.TAG_DESCRIPTION);
			final String uri = MediaReader.extractUri(source);
			return GUIHelper.limitTextLength(description != null? description: (uri != null? java.nio.file.Path.of(uri).getFileName().toString(): id));
		}

		return GUIHelper.limitTextLength(SourceHandler.getInstance()
			.getDisplayText(source, model));
	}

}
