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

import java.util.regex.Pattern;


/**
 * Whether the text of a note says one thing and its media type another: a text of HTML tags declared Markdown (the reports would not remove
 * the tags) or a text of Markdown marks declared HTML (the reports would take it as HTML, and show the marks as written). It is a hint to
 * ask the user before saving, not a check: a text that has both is left alone, as Markdown can hold HTML.
 */
public final class MimeMismatch{

	/** What is wrong, if anything. */
	public enum Kind{
		NONE, HTML_IN_MARKDOWN, MARKDOWN_IN_HTML
	}

	private static final Pattern HTML_TAG = Pattern.compile(
		"</?(?:p|br|b|i|u|em|strong|div|span|a|ul|ol|li|h[1-6]|table|tr|td|th|img|blockquote|pre|code)(?:\\s[^<>]*)?/?>", Pattern.CASE_INSENSITIVE);
	private static final Pattern MARKDOWN_MARK = Pattern.compile(
		"^(?:#{1,6} \\S|\\s*[-*+] \\S|\\s*\\d+\\. \\S|> |```)|\\*\\*[^*\\n]+\\*\\*|\\[[^\\]\\n]+\\]\\([^)\\n]+\\)", Pattern.MULTILINE);


	private MimeMismatch(){}


	/**
	 * @param mime	The media type of the note (blank if it has none).
	 * @param text	The text of the note.
	 * @return	What does not fit between the two.
	 */
	public static Kind check(final String mime, final String text){
		if(mime == null || text == null || text.isBlank())
			return Kind.NONE;

		final boolean html = HTML_TAG.matcher(text).find();
		final boolean markdown = MARKDOWN_MARK.matcher(text).find();
		if(mime.contains("markdown") && html && !markdown)
			return Kind.HTML_IN_MARKDOWN;
		if(mime.contains("html") && markdown && !html)
			return Kind.MARKDOWN_IN_HTML;
		return Kind.NONE;
	}

}
