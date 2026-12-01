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
package io.github.mtrevisan.familylegacy.ui.components.markdown;


/**
 * The sources a Markdown text can cite (with a link to the record of the source, {@code [text](flef:S12)}): the editor asks it to choose one,
 * and for the title to write when the user has selected no text. It is the editor that knows the records; this package does not.
 */
public interface CitationSources{

	/** @return	the identifier of the source the user chooses, or {@code null} if nothing is chosen. */
	String choose();

	/** @return	the identifier of the media record (an image) the user chooses, or {@code null} if nothing is chosen (or there are none to choose). */
	default String chooseMedia(){
		return null;
	}

	/** @return	the address of the image of a media record as the Preview can load it ({@code file:///C:/pics/a.png}), or {@code null} if there is none. */
	default String mediaAddress(final String id){
		return null;
	}

	/** @return	the text of the link of a citation when no text is selected (the title of the source, shortened), or {@code null} if there is no such source. */
	String label(String id);

}
