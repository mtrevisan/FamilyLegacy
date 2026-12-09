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
package io.github.mtrevisan.familylegacy.quality;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.MediaReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.apache.commons.lang3.StringUtils;

import java.nio.file.Files;
import java.nio.file.Path;


/**
 * The files of the media of another file, seen from the folder of the open one.
 * <p>
 * A relative path of a media is relative to the folder of its file: put into another file, in another folder, it would point nowhere.
 * Before the two files are put together, the relative paths of the other one that lead to an existing file are rewritten so that they
 * lead to the same file from the folder of the open one (relative to it when it can be, absolute otherwise); the others are left as they
 * are, the file being missing in either case.
 */
public final class IncomingMedia{

	private IncomingMedia(){}


	/**
	 * @param incoming	The model of the other file, whose media are changed.
	 * @param incomingFolder	The folder of the other file.
	 * @param openFolder	The folder of the open file ({@code null} if it has none yet: the paths then become absolute).
	 * @return	How many media were changed.
	 */
	public static int rebase(final FLEFModel incoming, final Path incomingFolder, final Path openFolder){
		if(incomingFolder == null || incomingFolder.equals(openFolder))
			return 0;

		int changed = 0;
		for(final FLEFRecord media : incoming.getRecordsByType(MediaReader.TYPE)){
			final String location = MediaReader.extractUri(media);
			if(StringUtils.isBlank(location))
				continue;

			//a path that is already absolute, or a web address, does not depend on the folder
			final Path viaIncoming = MediaFiles.localPath(location.strip(), incomingFolder.toString());
			final Path viaOpen = (openFolder != null? MediaFiles.localPath(location.strip(), openFolder.toString()): null);
			if(viaIncoming == null || viaIncoming.equals(viaOpen) || !Files.exists(viaIncoming))
				continue;

			final Path absolute = viaIncoming.toAbsolutePath()
				.normalize();
			String rewritten = absolute.toString();
			if(openFolder != null)
				try{
					rewritten = openFolder.toAbsolutePath()
						.normalize()
						.relativize(absolute)
						.toString();
				}
				catch(final IllegalArgumentException ignored){
					//(another drive: the path stays absolute)
				}
			final FLEFRecord uri = FLEFRecordHelper.findChildren(media, MediaReader.TAG_URI)
				.stream()
				.findFirst()
				.orElse(null);
			if(uri != null){
				uri.setValue(rewritten.replace('\\', '/'));
				changed ++;
			}
		}
		return changed;
	}

}
