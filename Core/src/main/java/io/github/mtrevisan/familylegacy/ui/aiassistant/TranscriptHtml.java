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
package io.github.mtrevisan.familylegacy.ui.aiassistant;

import io.github.mtrevisan.familylegacy.io.model.record.RecordAddress;
import org.apache.commons.lang3.StringUtils;


/**
 * The text of a conversation as the window shows it: what the model wrote becomes plain paragraphs and lists with the bold it asked for, and
 * every address of a record in it ({@code flef:I12}) becomes a link that opens the record. Nothing the model writes is ever taken as HTML.
 */
final class TranscriptHtml{

	static final String SCHEME = "flef:";
	private static final String BOLD = "**";


	private TranscriptHtml(){}


	/** @return	The text with what HTML reserves written as text. */
	static String escape(final String text){
		final StringBuilder escaped = new StringBuilder(text.length() + 16);
		for(int i = 0; i < text.length(); i ++){
			final char c = text.charAt(i);
			switch(c){
				case '&' -> escaped.append("&amp;");
				case '<' -> escaped.append("&lt;");
				case '>' -> escaped.append("&gt;");
				case '"' -> escaped.append("&quot;");
				default -> escaped.append(c);
			}
		}
		return escaped.toString();
	}

	/**
	 * @param text	What the model wrote.
	 * @return	It as HTML: lines that start with a hyphen or an asterisk are list items, a pair of double asterisks is bold, the addresses of
	 * 	the records are links.
	 */
	static String answer(final String text){
		final StringBuilder html = new StringBuilder();
		for(final String line : StringUtils.splitPreserveAllTokens(text.replace("\r", StringUtils.EMPTY), '\n')){
			final String stripped = line.strip();
			if(stripped.isEmpty()){
				html.append("<br>");
				continue;
			}

			final boolean item = (stripped.startsWith("- ") || stripped.startsWith("* "));
			final String content = (item? stripped.substring(2): stripped);
			html.append(item? "&nbsp;&nbsp;&bull; ": StringUtils.EMPTY)
				.append(linkify(bold(escape(content))))
				.append("<br>");
		}
		return html.toString();
	}

	/** @return	The text with the pairs of double asterisks as bold (if they do not pair up, the text stays as written). */
	static String bold(final String escaped){
		final String[] parts = StringUtils.splitByWholeSeparatorPreserveAllTokens(escaped, BOLD);
		//n separators make n + 1 parts: they pair up if n is even
		if(parts.length < 3 || parts.length % 2 == 0)
			return escaped;

		final StringBuilder bold = new StringBuilder(escaped.length() + 16);
		for(int i = 0; i < parts.length; i ++){
			bold.append(parts[i]);
			if(i < parts.length - 1)
				bold.append(i % 2 == 0? "<b>": "</b>");
		}
		return bold.toString();
	}

	/** @return	The text with every address of a record that exists as a syntax as a link. */
	static String linkify(final String text){
		final StringBuilder out = new StringBuilder(text.length() + 32);
		int from = 0;
		while(true){
			final int start = text.indexOf(SCHEME, from);
			if(start < 0)
				break;

			int end = start + SCHEME.length();
			while(end < text.length() && (Character.isLetterOrDigit(text.charAt(end)) || text.charAt(end) == '_'))
				end ++;
			final String candidate = text.substring(start, end);
			out.append(text, from, start);
			if(end > start + SCHEME.length() && RecordAddress.parse(candidate).isPresent())
				out.append("<a href=\"").append(candidate).append("\">").append(candidate).append("</a>");
			else
				out.append(candidate);
			from = end;
		}
		return out.append(text.substring(from)).toString();
	}

}
