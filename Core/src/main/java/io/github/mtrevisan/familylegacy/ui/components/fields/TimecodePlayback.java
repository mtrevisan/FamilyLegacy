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
import io.github.mtrevisan.familylegacy.ui.components.markdown.Timecode;
import io.github.mtrevisan.familylegacy.ui.helpers.MediaPlayerLauncher;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;

import java.awt.Window;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleConsumer;
import java.util.function.Supplier;


/**
 * Opens the recording of a transcript at a time written in its text ({@code [00:12:30]}): the audio or video media of the record (the
 * media parts of an extract) or, failing that, the first media record linked in the text ({@code [the interview](flef:M12)}).
 */
public final class TimecodePlayback implements DoubleConsumer{

	private static final String LINK_PREFIX = "flef:";

	private final Window owner;
	private final FLEFModel model;
	private final Supplier<List<String>> mediaIds;
	private final Supplier<String> text;


	/**
	 * @param owner	The window the messages are shown from.
	 * @param model	The model that has the media records.
	 * @param mediaIds	The identifiers of the media the record itself has (the ones of the media parts of an extract), or {@code null}.
	 * @param text	The text of the transcript, whose links to media records are looked at after the previous ones.
	 */
	public TimecodePlayback(final Window owner, final FLEFModel model, final Supplier<List<String>> mediaIds, final Supplier<String> text){
		this.owner = owner;
		this.model = model;
		this.mediaIds = mediaIds;
		this.text = text;
	}


	@Override
	public void accept(final double seconds){
		final List<String> candidates = new ArrayList<>();
		if(mediaIds != null)
			candidates.addAll(mediaIds.get());
		candidates.addAll(linkedIds(text.get()));

		final Path recording = findRecording(candidates);
		if(recording == null){
			MessageDialogs.show(owner, I18N.t("text.markdown.timecode.no_recording"));
			return;
		}

		if(!MediaPlayerLauncher.open(recording, seconds))
			MessageDialogs.show(owner, I18N.tf("text.markdown.timecode.opened_from_start", recording.getFileName().toString(),
				Timecode.format(seconds)));
	}

	/** @return	the file of the first media (in the order of the identifiers) that is an audio or a video whose file exists, or {@code null}. */
	private Path findRecording(final List<String> ids){
		for(final String id : ids){
			final FLEFRecord media = model.getRecordById(id);
			if(!MediaReader.isOfType(media))
				continue;

			final String uri = MediaReader.extractUri(media);
			if(uri == null)
				continue;

			final String kind = (MediaReader.extractKind(media) != null? MediaReader.extractKind(media): MediaReader.inferKind(uri));
			if(!MediaReader.ENUM_KIND_AUDIO.equalsIgnoreCase(kind) && !MediaReader.ENUM_KIND_VIDEO.equalsIgnoreCase(kind))
				continue;

			try{
				final Path file = Path.of(uri);
				if(Files.isRegularFile(file))
					return file;
			}
			catch(final InvalidPathException ignored){
				//(an address that is not a file of this computer)
			}
		}
		return null;
	}

	/** @return	the identifiers of the records linked in a text ({@code [text](flef:M12)}, {@code ![text](flef:M12)}), in the order they appear, with no repetition. */
	static List<String> linkedIds(final String text){
		final List<String> ids = new ArrayList<>();
		if(text == null)
			return ids;

		int i = text.indexOf(LINK_PREFIX);
		while(i >= 0){
			int end = i + LINK_PREFIX.length();
			while(end < text.length() && Character.isLetterOrDigit(text.charAt(end)))
				end ++;
			final String id = text.substring(i + LINK_PREFIX.length(), end);
			if(!id.isEmpty() && !ids.contains(id))
				ids.add(id);
			i = text.indexOf(LINK_PREFIX, end);
		}
		return ids;
	}

}
