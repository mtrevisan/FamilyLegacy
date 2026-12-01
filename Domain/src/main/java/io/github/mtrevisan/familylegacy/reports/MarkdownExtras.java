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
package io.github.mtrevisan.familylegacy.reports;

import io.github.mtrevisan.reports.ReportEmoji;
import io.github.mtrevisan.reports.ReportMarkup;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;


/**
 * What the Markdown of a note has that the renderers do not read as it is, written as what they do: a link defined apart ({@code [text][id]} with
 * {@code [id]: https://x.org} on a line) is a link ({@code [text](https://x.org)}), the HTML tags of a few kinds ({@code <b>}, {@code <i>},
 * {@code <sup>}, {@code <br>}...) are the marks that mean the same ({@code **}, {@code *}, {@code ^}, a break of the line), the codes of the emoji
 * ({@code :smile:}) are the emoji, and the comments ({@code <!-- -->}, {@code %% %%}) are not there. What is in a block of code, or in a code span,
 * is left as it is.
 */
final class MarkdownExtras{

	private static final Set<String> DROPPED_TAGS = Set.of("u", "ins", "small", "kbd");
	private static final String FENCE_BACKTICKS = "```";
	private static final String FENCE_TILDES = "~~~";
	private static final String DEFINITION_END = "]:";


	private MarkdownExtras(){}


	/**
	 * @param text	The text of a note in Markdown (can be {@code null}).
	 * @return	The text with what it has written as the renderers read it.
	 */
	static String expand(final String text){
		if(text == null || text.isEmpty())
			return text;

		final String uncommented = withoutComments(text);
		final List<String> lines = new ArrayList<>(List.of(StringUtils.splitPreserveAllTokens(uncommented, '\n')));

		//the links that are defined apart, and the lines that define them
		final Map<String, String> references = new HashMap<>();
		boolean fenced = false;
		for(int i = 0; i < lines.size(); i ++){
			final String line = lines.get(i);
			final String stripped = line.strip();
			if(stripped.startsWith(FENCE_BACKTICKS) || stripped.startsWith(FENCE_TILDES)){
				fenced = !fenced;
				continue;
			}
			if(!fenced && isDefinition(line, references)){
				lines.remove(i);
				i --;
			}
		}

		final StringBuilder out = new StringBuilder(uncommented.length());
		fenced = false;
		for(int i = 0; i < lines.size(); i ++){
			final String line = lines.get(i);
			final String stripped = line.strip();
			final boolean fence = (stripped.startsWith(FENCE_BACKTICKS) || stripped.startsWith(FENCE_TILDES));
			if(fence)
				fenced = !fenced;
			out.append(fence || fenced? line: expandLine(line, references));
			if(i < lines.size() - 1)
				out.append('\n');
		}
		return out.toString();
	}

	/** @return	Whether the line defines a link ({@code [id]: https://x.org "title"}): it is put in the map, by the label in lower case. */
	private static boolean isDefinition(final String line, final Map<String, String> references){
		if(!line.startsWith("[") || line.startsWith("[^"))
			return false;

		final int end = line.indexOf(DEFINITION_END);
		if(end < 2 || StringUtils.containsAny(line.substring(1, end), '[', ']'))
			return false;

		final String rest = line.substring(end + DEFINITION_END.length()).strip();
		if(rest.isEmpty())
			return false;

		final int space = rest.indexOf(' ');
		references.putIfAbsent(line.substring(1, end).strip().toLowerCase(Locale.ROOT), (space > 0? rest.substring(0, space): rest));
		return true;
	}

	/** A line without what is between backticks changed. */
	private static String expandLine(final String line, final Map<String, String> references){
		if(line.indexOf('[') < 0 && line.indexOf('<') < 0 && line.indexOf(':') < 0)
			return line;

		final StringBuilder out = new StringBuilder(line.length());
		int start = 0;
		boolean code = false;
		for(int i = 0; i <= line.length(); i ++)
			if(i == line.length() || line.charAt(i) == '`'){
				final String segment = line.substring(start, i);
				out.append(code? segment: expandText(segment, references));
				if(i < line.length())
					out.append('`');
				start = i + 1;
				code = !code;
			}
		return out.toString();
	}

	private static String expandText(final String text, final Map<String, String> references){
		return ReportEmoji.replaceCodes(htmlTags(references.isEmpty()? text: referenceLinks(text, references)));
	}

	/** @return	The text with the links of a reference ({@code [text][id]}, {@code [text][]}) written as links to their address. */
	private static String referenceLinks(final String text, final Map<String, String> references){
		final StringBuilder out = new StringBuilder(text.length() + 16);
		int i = 0;
		while(i < text.length()){
			final int open = text.indexOf('[', i);
			if(open < 0){
				out.append(text, i, text.length());
				break;
			}

			final int close = text.indexOf(']', open + 1);
			if(close < 0 || close + 1 >= text.length() || text.charAt(close + 1) != '['){
				out.append(text, i, open + 1);
				i = open + 1;
				continue;
			}

			final int end = text.indexOf(']', close + 2);
			final String label = text.substring(open + 1, close);
			final String id = (end < 0? null: (end == close + 2? label: text.substring(close + 2, end)));
			final String address = (id != null? references.get(id.strip().toLowerCase(Locale.ROOT)): null);
			if(address == null){
				out.append(text, i, open + 1);
				i = open + 1;
				continue;
			}

			out.append(text, i, open).append('[').append(label).append("](").append(address).append(')');
			i = end + 1;
		}
		return out.toString();
	}

	/** @return	The text with the HTML tags of a few kinds written as the marks that mean the same; the other tags are as they are. */
	private static String htmlTags(final String text){
		if(text.indexOf('<') < 0)
			return text;

		final StringBuilder out = new StringBuilder(text.length());
		int i = 0;
		while(i < text.length()){
			final char c = text.charAt(i);
			final int end = (c == '<'? text.indexOf('>', i + 1): -1);
			if(end < 0 || end - i > 12){
				out.append(c);
				i ++;
				continue;
			}

			String body = text.substring(i + 1, end).strip();
			final boolean closing = body.startsWith("/");
			if(closing)
				body = body.substring(1).strip();
			if(body.endsWith("/"))
				body = body.substring(0, body.length() - 1).strip();
			final String mark = markOf(body.toLowerCase(Locale.ROOT));
			if(mark == null){
				out.append(c);
				i ++;
				continue;
			}

			out.append(mark);
			i = end + 1;
		}
		return out.toString();
	}

	/** @return	The mark that an HTML tag of a name means ({@code b}: {@code **}), empty if the tag is only dropped, {@code null} if it is not one of these. */
	private static String markOf(final String name){
		return switch(name){
			case "b", "strong" -> "**";
			case "i", "em" -> "*";
			case "s", "del" -> "~~";
			case "sub" -> "~";
			case "sup" -> "^";
			case "mark" -> "==";
			case "code" -> "`";
			case "br" -> String.valueOf(ReportMarkup.LINE_BREAK);
			default -> (DROPPED_TAGS.contains(name)? "": null);
		};
	}

	/** @return	The text without the comments: what is between {@code <!--} and {@code -->} (also on several lines) and between two {@code %%}. */
	private static String withoutComments(final String text){
		String result = text;
		if(result.contains("<!--"))
			result = withoutBetween(result, "<!--", "-->");
		if(result.contains("%%"))
			result = withoutBetween(result, "%%", "%%");
		return result;
	}

	private static String withoutBetween(final String text, final String opening, final String closing){
		final StringBuilder sb = new StringBuilder(text.length());
		int start = 0;
		while(true){
			final int open = text.indexOf(opening, start);
			final int close = (open >= 0? text.indexOf(closing, open + opening.length()): -1);
			if(open < 0 || close < 0)
				break;

			sb.append(text, start, open);
			start = close + closing.length();
		}
		return sb.append(text, start, text.length()).toString();
	}

}
