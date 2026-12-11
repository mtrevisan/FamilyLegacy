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

import io.github.mtrevisan.familylegacy.privacy.PrivacyPolicy;
import io.github.mtrevisan.familylegacy.search.query.QueryNode;

import java.nio.file.Path;


/**
 * What the user chose for an export.
 *
 * @param scope	Which part of the tree is written.
 * @param focusId	The current individual, for {@link ExportScope#PERSON_AND_RELATIVES}.
 * @param tag	The tag, for {@link ExportScope#TAGGED}.
 * @param group	The query of the group (a saved search), for {@link ExportScope#GROUP}: its members are computed when the export is prepared.
 * @param privacy	The privacy policy: the records and data it hides are not written.
 * @param includeMedia	Whether the media are written (as references to the files: the files are not copied).
 * @param sources	How much of the sources is written.
 * @param projectDirectory	The directory of the open project file (may be {@code null}): the relative file names of the media are resolved
 * 	against it.
 */
public record ExportOptions(ExportScope scope, String focusId, String tag, QueryNode group, PrivacyPolicy privacy, boolean includeMedia,
		SourceLevel sources, Path projectDirectory){

	public ExportOptions(final ExportScope scope, final String focusId, final String tag, final QueryNode group, final PrivacyPolicy privacy,
			final boolean includeMedia, final SourceLevel sources){
		this(scope, focusId, tag, group, privacy, includeMedia, sources, null);
	}

	public ExportOptions{
		if(scope == null)
			scope = ExportScope.WHOLE_TREE;
		if(privacy == null)
			privacy = PrivacyPolicy.SHOW_ALL;
		if(sources == null)
			sources = SourceLevel.FULL;
	}


	/** @return	The options that write everything. */
	public static ExportOptions everything(){
		return new ExportOptions(ExportScope.WHOLE_TREE, null, null, null, PrivacyPolicy.SHOW_ALL, true, SourceLevel.FULL);
	}

}
