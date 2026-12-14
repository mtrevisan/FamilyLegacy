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

import io.github.mtrevisan.reports.ReportEmoji;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;


/**
 * A small Markdown to HTML converter for the help pages, producing the HTML 3.2 (plus a little CSS) that the Swing editor pane
 * understands.
 * <p>
 * Supported: headings ({@code #} to {@code ######}), paragraphs, bullet and numbered lists (nested by indentation), fenced code
 * blocks, block quotes, horizontal rules, tables (with the alignment of the columns), and inline {@code code}, <b>bold</b>, <i>italic</i>
 * (with asterisks or underscores, also both together), <s>strikethrough</s>, links, images, footnotes and entities. Anything else is shown as text. Every heading gets an anchor named as its {@linkplain #slug(String) slug}, so that a link can point to it.
 */
public final class MarkdownToHtml{

	private static final String STYLE = """
		body { font-family: SansSerif; font-size: 13px; margin: 14px; }
		h1 { font-size: 22px; margin-top: 4px; margin-bottom: 8px; }
		h2 { font-size: 17px; margin-top: 18px; margin-bottom: 6px; }
		h3 { font-size: 14px; margin-top: 14px; margin-bottom: 4px; }
		h4 { font-size: 13px; margin-top: 10px; margin-bottom: 4px; }
		h5 { font-size: 13px; font-style: italic; margin-top: 8px; margin-bottom: 3px; }
		h6 { font-size: 12px; font-style: italic; color: #555555; margin-top: 8px; margin-bottom: 3px; }
		p, li { margin-top: 3px; margin-bottom: 3px; }
		.mark { background-color: #fff176; }
		dt { font-weight: bold; margin-top: 4px; }
		dd { margin-left: 20px; }
		ul, ol { margin-left: 20px; }
		code { font-family: Monospaced; font-size: 13px; background-color: #eeeeee; }
		pre { font-family: Monospaced; font-size: 13px; background-color: #eeeeee; margin: 6px; }
		blockquote { margin-left: 18px; color: #555555; }
		th { background-color: #e4e4e4; }
		""";


	private static final int MAX_HEADING_LEVEL = 6;
	/** What stands for a break of the line inside the text of a paragraph (two spaces, or a backslash, at the end of the line). */
	private static final char HARD_BREAK = '\u2028';
	/** Whether the text of a link is being written: an address inside it is not a second link. */
	private static final ThreadLocal<Boolean> NO_LINKS = new ThreadLocal<>();
	/** The HTML tags that a text can have, written as they are. */
	private static final Set<String> HTML_TAGS = Set.of("b", "i", "u", "s", "em", "strong", "sub", "sup", "code", "kbd", "br", "mark", "small", "del", "ins");
	/** How the images of the media records show in the page being converted (the conversion is not shared between threads). */
	private static final ThreadLocal<Function<String, String>> MEDIA_ADDRESS = new ThreadLocal<>();
	/** Whether the times of a recording are links in the page being converted. */
	private static final ThreadLocal<Boolean> TIMECODES = new ThreadLocal<>();
	/** The scheme of the address of the link of a time of a recording: {@code time:750} is the second 750. */
	public static final String TIME_SCHEME = "time:";
	private static final int EMOJI_MAX = 24;
	private MarkdownToHtml(){}


	/** @return	the HTML document (with its style) of the page. */
	public static String document(final String markdown){
		return document(markdown, null);
	}

	/**
	 * @param mediaAddress	Gives the address of the image of the media record whose identifier is passed ({@code ![alt](flef:M12)}), or {@code null} if there is
	 * 	none; {@code null} to show such an image as its alternative text.
	 * @return	the HTML document (with its style) of the page.
	 */
	public static String document(final String markdown, final Function<String, String> mediaAddress){
		return document(markdown, mediaAddress, false);
	}

	/**
	 * @param timecodes	Whether a time of a recording ({@code [00:12:30]}, see {@link Timecode}) is a link, whose address is {@code time:} and the
	 * 	seconds ({@link #TIME_SCHEME}).
	 */
	public static String document(final String markdown, final Function<String, String> mediaAddress, final boolean timecodes){
		return "<html><head><style>" + STYLE + "</style></head><body>" + convert(markdown, mediaAddress, timecodes) + "</body></html>";
	}

	/** @return	the HTML of the body of the page. */
	public static String convert(final String markdown){
		return convert(markdown, null);
	}

	/** @return	the HTML of the body of the page, with the images of the media records as {@code mediaAddress} says. */
	public static String convert(final String markdown, final Function<String, String> mediaAddress){
		return convert(markdown, mediaAddress, false);
	}

	/** @return	the HTML of the body of the page, with the times of a recording as links if {@code timecodes}. */
	public static String convert(final String markdown, final Function<String, String> mediaAddress, final boolean timecodes){
		MEDIA_ADDRESS.set(mediaAddress != null? mediaAddress: id -> null);
		if(timecodes)
			TIMECODES.set(Boolean.TRUE);
		try{
			return convertWithMedia(markdown);
		}
		finally{
			MEDIA_ADDRESS.remove();
			TIMECODES.remove();
		}
	}

	private static String convertWithMedia(final String markdown){
		final StringBuilder html = new StringBuilder();
		final Footnotes footnotes = new Footnotes();
		final List<String> lines = footnotes.extract(withoutComments(markdown).lines().toList());
		FOOTNOTES.set(footnotes);
		SLUGS.set(new HashMap<>());
		try{
			blocks(lines, html);
			footnotes.write(html);
		}
		finally{
			FOOTNOTES.remove();
			SLUGS.remove();
		}
		return html.toString();
	}


	/* ======================================================================
	 *                          Footnotes
	 * ====================================================================== */

	/** The footnotes of the page being converted (the conversion is not shared between threads). */
	private static final ThreadLocal<Footnotes> FOOTNOTES = new ThreadLocal<>();

	/**
	 * The footnotes of a page: {@code text[^label]} in the text, {@code [^label]: note} (a line, with the lines indented under it that go on)
	 * wherever it is. The references are numbered in the order they are written, and the notes are listed, in that order, at the end of the page.
	 */
	private static final class Footnotes{

		private static final String OPEN = "[^";
		private static final String DEFINITION_END = "]:";

		/** The text of each note, by label. */
		private final Map<String, String> definitions = new LinkedHashMap<>();
		/** The labels referenced, in the order of their first reference. */
		private final List<String> order = new ArrayList<>();
		/** The address of each link that is defined apart ({@code [id]: https://x.org}), by the label in lower case. */
		private final Map<String, String> references = new LinkedHashMap<>();


		/** @return	the lines without the ones of the definitions (that are kept apart; a definition inside a code block is not one). */
		List<String> extract(final List<String> lines){
			final List<String> rest = new ArrayList<>(lines.size());
			boolean fenced = false;
			for(int i = 0; i < lines.size(); i ++){
				final String line = lines.get(i);
				if(isFence(line.strip())){
					fenced = !fenced;
					rest.add(line);
					continue;
				}
				if(!fenced && addReference(line))
					continue;
				final int close = (fenced || !line.startsWith(OPEN)? -1: line.indexOf(DEFINITION_END));
				if(close <= OPEN.length() || StringUtils.containsAny(line.substring(OPEN.length(), close), ' ', '[', ']')){
					rest.add(line);
					continue;
				}

				final StringBuilder note = new StringBuilder(line.substring(close + DEFINITION_END.length()).strip());
				while(i + 1 < lines.size() && !lines.get(i + 1).isBlank() && (lines.get(i + 1).startsWith("    ") || lines.get(i + 1).startsWith("\t"))){
					i ++;
					note.append(' ').append(lines.get(i).strip());
				}
				definitions.putIfAbsent(line.substring(OPEN.length(), close), note.toString());
			}
			return rest;
		}

		/**
		 * Keeps the definition of a link ({@code [id]: https://x.org "title"}) if the line is one.
		 *
		 * @return	whether the line is one.
		 */
		private boolean addReference(final String line){
			if(!line.startsWith("[") || line.startsWith(OPEN))
				return false;

			final int end = line.indexOf(DEFINITION_END);
			if(end < 2 || StringUtils.containsAny(line.substring(1, end), '[', ']'))
				return false;

			final String rest = line.substring(end + DEFINITION_END.length()).strip();
			if(rest.isEmpty())
				return false;

			final int space = rest.indexOf(' ');
			//(a line that starts with a label but whose rest is not an address, like "[1]: Parish register of Santa Maria", is text)
			if(!looksLikeAddress(space > 0? rest.substring(0, space): rest))
				return false;
			references.putIfAbsent(line.substring(1, end).strip().toLowerCase(Locale.ROOT), (space > 0? rest.substring(0, space): rest));
			return true;
		}

		private static boolean looksLikeAddress(final String token){
			return (token.contains("://") || StringUtils.startsWithAny(token, "mailto:", "#", "/", "./", "../", "www.", "flef:", "<")
				|| token.indexOf('/') > 0 || token.indexOf('.') > 0 && token.indexOf('.') < token.length() - 1 && !token.endsWith(",")
				&& !token.endsWith(";"));
		}

		/** @return	the address of the link that has the label, {@code null} if there is none. */
		String reference(final String label){
			return references.get(label.strip().toLowerCase(Locale.ROOT));
		}

		/** @return	the number of a note, the first time it is referenced the next one; 0 if the label has no note. */
		int number(final String label){
			if(!definitions.containsKey(label))
				return 0;

			int index = order.indexOf(label);
			if(index < 0){
				order.add(label);
				index = order.size() - 1;
			}
			return index + 1;
		}

		/** Writes the notes that were referenced, as a numbered list. */
		void write(final StringBuilder html){
			if(order.isEmpty())
				return;

			html.append("<hr>\n<ol>\n");
			//(a note can refer to another: the list may grow while it is written)
			for(int i = 0; i < order.size(); i ++){
				final String label = order.get(i);
				html.append("<li><a name=\"fn-").append(attribute(label)).append("\"></a>").append(inline(definitions.get(label)))
					.append(" <a href=\"#fnref-").append(attribute(label)).append("\">^</a></li>\n");
			}
			html.append("</ol>\n");
		}

	}

	/** @return	where the reference to a note that starts at {@code start} ends (and it is written to {@code out}), or -1 if it is not one. */
	private static int footnoteReference(final String text, final int start, final StringBuilder out){
		final Footnotes footnotes = FOOTNOTES.get();
		if(footnotes == null || !text.startsWith("[^", start))
			return -1;

		final int close = text.indexOf(']', start + 2);
		if(close <= start + 2)
			return -1;

		final String label = text.substring(start + 2, close);
		final int number = footnotes.number(label);
		if(number == 0)
			return -1;

		out.append("<sup><a name=\"fnref-").append(attribute(label)).append("\"></a><a href=\"#fn-").append(attribute(label)).append("\">")
			.append(number).append("</a></sup>");
		return close + 1;
	}

	/** @return	the text of the first level 1 heading, or {@code null} if there is none. */
	public static String title(final String markdown){
		for(final String line : outsideCode(markdown)){
			final int level = headingLevel(line);
			if(level == 1)
				return line.substring(2).trim();
		}
		return null;
	}

	/** @return	the lines of the page that are not inside a fenced block of code (the fences themselves are left out too). */
	private static List<String> outsideCode(final String markdown){
		final List<String> lines = new ArrayList<>();
		boolean fenced = false;
		for(final String line : (Iterable<String>)markdown.lines()::iterator){
			if(isFence(line.strip()))
				fenced = !fenced;
			else if(!fenced)
				lines.add(line);
		}
		return lines;
	}

	/** A heading of a page: its level (1 to 4) and its text without the markup. */
	public record Heading(int level, String text){}

	/** @return	every heading of the page, in order. */
	public static List<Heading> headings(final String markdown){
		final List<Heading> headings = new ArrayList<>();
		for(final String line : outsideCode(markdown)){
			final int level = headingLevel(line);
			if(level > 0)
				headings.add(new Heading(level, plainText(line.substring(level + 1).trim())));
		}
		return headings;
	}

	/** @return	the slugs of every heading of the page, in order. */
	public static List<String> anchors(final String markdown){
		final List<String> anchors = new ArrayList<>();
		final Map<String, Integer> seen = new HashMap<>();
		for(final String line : outsideCode(markdown)){
			final int level = headingLevel(line);
			if(level > 0)
				anchors.add(uniqueSlug(slug(line.substring(level + 1).trim()), seen));
		}
		return anchors;
	}

	/** @return	the name of the anchor of a heading: lower case letters and digits, the spaces and hyphens become hyphens. */
	public static String slug(final String heading){
		final StringBuilder slug = new StringBuilder();
		for(final char c : plainText(heading).toLowerCase(Locale.ROOT).toCharArray())
			if(Character.isLetterOrDigit(c))
				slug.append(c);
			else if(c == ' ' || c == '-')
				slug.append('-');
		return slug.toString();
	}

	/** Every {@code [text](target)} of the page, in order (the images are not links). */
	public static List<String> links(final String markdown){
		final List<String> links = new ArrayList<>();
		boolean fenced = false;
		for(final String line : (Iterable<String>)markdown.lines()::iterator){
			if(line.stripLeading().startsWith("```")){
				fenced = !fenced;
				continue;
			}
			if(fenced)
				continue;

			final String text = withoutInlineCode(line);
			int from = 0;
			while(true){
				final int close = text.indexOf("](", from);
				if(close < 0)
					break;
				final int end = text.indexOf(')', close + 2);
				if(end < 0)
					break;
				if(text.lastIndexOf('[', close) >= 0)
					links.add(text.substring(close + 2, end).trim());
				from = end + 1;
			}
		}
		return links;
	}


	/** The line without the text between backticks, where a {@code [x](y)} is an example and not a link. */
	private static String withoutInlineCode(final String line){
		final StringBuilder text = new StringBuilder();
		boolean code = false;
		for(final char c : line.toCharArray()){
			if(c == '`')
				code = !code;
			else if(!code)
				text.append(c);
		}
		return text.toString();
	}


	/* ======================================================================
	 *                          Blocks
	 * ====================================================================== */

	private static void blocks(final List<String> lines, final StringBuilder html){
		int i = 0;
		while(i < lines.size()){
			final String line = lines.get(i);
			final String trimmed = line.strip();

			if(trimmed.isEmpty()){
				i ++;
			}
			else if(isFence(trimmed)){
				i = codeBlock(lines, i, html);
			}
			else if(isIndentedCode(lines, i)){
				i = indentedCode(lines, i, html);
			}
			else if(trimmed.startsWith("$$")){
				i = mathBlock(lines, i, html);
			}
			else if(headingLevel(line) > 0){
				final int level = headingLevel(line);
				heading(level, line.substring(level + 1).trim(), html);
				i ++;
			}
			else if(setextLevel(lines, i) > 0){
				heading(setextLevel(lines, i), trimmed, html);
				i += 2;
			}
			else if(isRule(trimmed)){
				html.append("<hr>\n");
				i ++;
			}
			else if(trimmed.startsWith(">")){
				i = quote(lines, i, html);
			}
			else if(isTableStart(lines, i)){
				i = table(lines, i, html);
			}
			else if(listItem(line) != null){
				i = list(lines, i, html);
			}
			else if(definitionAt(lines, i)){
				i = definitions(lines, i, html);
			}
			else{
				i = paragraph(lines, i, html);
			}
		}
	}

	/** The headings of the page being converted, by slug: two headings with the same text do not get the same anchor. */
	private static final ThreadLocal<Map<String, Integer>> SLUGS = new ThreadLocal<>();

	/** @return	the slug, followed by {@code -2}, {@code -3}... if the page already has a heading with it. */
	private static String uniqueSlug(final String slug, final Map<String, Integer> seen){
		final int count = seen.merge(slug, 1, Integer::sum);
		return (count == 1? slug: slug + "-" + count);
	}

	private static void heading(final int level, final String text, final StringBuilder html){
		final Map<String, Integer> seen = SLUGS.get();
		final String slug = (seen != null? uniqueSlug(slug(text), seen): slug(text));
		html.append("<h").append(level).append("><a name=\"").append(slug).append("\"></a>")
			.append(inline(text)).append("</h").append(level).append(">\n");
	}

	/** @return	whether the line opens (or closes) a fenced block of code: three or more backticks or tildes. */
	private static boolean isFence(final String trimmed){
		return (trimmed.startsWith("```") || trimmed.startsWith("~~~"));
	}

	private static int codeBlock(final List<String> lines, final int start, final StringBuilder html){
		final String opening = lines.get(start).strip();
		final String fence = StringUtils.repeat(opening.charAt(0), 3);
		//(what follows the fence is the language of the code: it is not shown)
		html.append("<pre>");
		int i = start + 1;
		while(i < lines.size() && !lines.get(i).strip().startsWith(fence)){
			html.append(escape(lines.get(i))).append('\n');
			i ++;
		}
		html.append("</pre>\n");
		return i + 1;
	}

	/** @return	whether the line is indented by four spaces (or a tab) and what is before it is a blank line or nothing: a block of code. */
	private static boolean isIndentedCode(final List<String> lines, final int index){
		final String line = lines.get(index);
		if(!(line.startsWith("    ") || line.startsWith("\t")) || line.isBlank())
			return false;

		return (index == 0 || lines.get(index - 1).isBlank());
	}

	private static int indentedCode(final List<String> lines, final int start, final StringBuilder html){
		html.append("<pre>");
		int i = start;
		while(i < lines.size()){
			final String line = lines.get(i);
			if(line.startsWith("    "))
				html.append(escape(line.substring(4))).append('\n');
			else if(line.startsWith("\t"))
				html.append(escape(line.substring(1))).append('\n');
			else if(line.isBlank() && i + 1 < lines.size() && (lines.get(i + 1).startsWith("    ") || lines.get(i + 1).startsWith("\t")))
				html.append('\n');
			else
				break;
			i ++;
		}
		html.append("</pre>\n");
		return i;
	}

	/** A block of math between two lines of {@code $$} (or in one line): it is shown as it is written, in the font of the code. */
	private static int mathBlock(final List<String> lines, final int start, final StringBuilder html){
		final String first = lines.get(start).strip();
		if(first.length() > 4 && first.endsWith("$$")){
			html.append("<pre>").append(escape(first.substring(2, first.length() - 2).strip())).append("</pre>\n");
			return start + 1;
		}

		html.append("<pre>");
		final String rest = first.substring(2).strip();
		if(!rest.isEmpty())
			html.append(escape(rest)).append('\n');
		int i = start + 1;
		while(i < lines.size() && !lines.get(i).strip().startsWith("$$")){
			html.append(escape(lines.get(i))).append('\n');
			i ++;
		}
		html.append("</pre>\n");
		return i + 1;
	}

	/** @return	1 or 2 if the line is a heading underlined by the next one ({@code ===}, {@code ---}), 0 if it is not. */
	private static int setextLevel(final List<String> lines, final int index){
		if(index + 1 >= lines.size())
			return 0;

		final String line = lines.get(index);
		if(line.startsWith("    ") || startsBlock(lines, index))
			return 0;

		final String underline = lines.get(index + 1).strip();
		if(underline.isEmpty())
			return 0;
		if(StringUtils.containsOnly(underline, '='))
			return 1;
		return (underline.length() >= 2 && StringUtils.containsOnly(underline, '-')? 2: 0);
	}

	/** @return	whether the line is a term of a list of definitions: the next one starts with a colon ({@code : the definition}). */
	private static boolean definitionAt(final List<String> lines, final int index){
		if(index + 1 >= lines.size() || lines.get(index).isBlank() || startsBlock(lines, index))
			return false;

		return lines.get(index + 1).stripLeading().startsWith(": ");
	}

	private static int definitions(final List<String> lines, final int start, final StringBuilder html){
		html.append("<dl>\n");
		int i = start;
		while(i < lines.size() && definitionAt(lines, i)){
			html.append("<dt>").append(inline(lines.get(i).strip())).append("</dt>\n");
			i ++;
			while(i < lines.size() && lines.get(i).stripLeading().startsWith(": ")){
				html.append("<dd>").append(inline(lines.get(i).stripLeading().substring(2).strip())).append("</dd>\n");
				i ++;
			}
			//(a blank line between two terms does not end the list)
			int next = i;
			while(next < lines.size() && lines.get(next).isBlank())
				next ++;
			if(next > i && next < lines.size() && definitionAt(lines, next))
				i = next;
		}
		html.append("</dl>\n");
		return i;
	}

	private static int quote(final List<String> lines, final int start, final StringBuilder html){
		final List<String> inner = new ArrayList<>();
		int i = start;
		while(i < lines.size() && lines.get(i).strip().startsWith(">")){
			final String text = lines.get(i).strip().substring(1);
			inner.add(text.startsWith(StringUtils.SPACE)? text.substring(1): text);
			i ++;
		}
		html.append("<blockquote>");
		blocks(inner, html);
		html.append("</blockquote>\n");
		return i;
	}

	private static int paragraph(final List<String> lines, final int start, final StringBuilder html){
		final StringBuilder text = new StringBuilder();
		int i = start;
		while(i < lines.size()){
			final String line = lines.get(i);
			final String trimmed = line.strip();
			if(trimmed.isEmpty() || (i > start && startsBlock(lines, i)))
				break;

			if(!text.isEmpty())
				text.append(text.charAt(text.length() - 1) == HARD_BREAK? "": " ");
			//(two spaces, or a backslash, at the end of a line break it)
			final boolean spaces = line.endsWith("  ");
			final boolean backslash = trimmed.endsWith(String.valueOf((char)92));
			text.append(backslash? trimmed.substring(0, trimmed.length() - 1).stripTrailing(): trimmed);
			if((spaces || backslash) && i + 1 < lines.size() && !lines.get(i + 1).isBlank())
				text.append(HARD_BREAK);
			i ++;
		}
		html.append("<p>").append(inline(text.toString())).append("</p>\n");
		return i;
	}

	private static boolean startsBlock(final List<String> lines, final int index){
		final String line = lines.get(index);
		final String trimmed = line.strip();
		return (isFence(trimmed) || trimmed.startsWith("$$") || headingLevel(line) > 0 || isRule(trimmed) || trimmed.startsWith(">")
			|| listItem(line) != null || isTableStart(lines, index));
	}

	private static int headingLevel(final String line){
		int level = 0;
		while(level < line.length() && line.charAt(level) == '#')
			level ++;
		return (level >= 1 && level <= MAX_HEADING_LEVEL && line.length() > level && line.charAt(level) == ' '? level: 0);
	}

	/** @return	whether the line is three or more dashes, asterisks or underscores (the spaces between them do not count: {@code * * *}). */
	private static boolean isRule(final String trimmed){
		final String marks = StringUtils.remove(trimmed, ' ');
		return (marks.length() >= 3 && (StringUtils.containsOnly(marks, '-') || StringUtils.containsOnly(marks, '*')
			|| StringUtils.containsOnly(marks, '_')));
	}


	/* ======================================================================
	 *                          Lists
	 * ====================================================================== */

	/** A list line: its indentation, whether it is numbered, the number it has (the first of a list says where it starts) and its text. */
	private record ListItem(int indent, boolean ordered, int number, String text){}

	private static ListItem listItem(final String line){
		final String stripped = line.stripLeading();
		final int indent = line.length() - stripped.length();
		if((stripped.startsWith("- ") || stripped.startsWith("* ") || stripped.startsWith("+ ")) && !isRule(stripped.strip()))
			return new ListItem(indent, false, 0, stripped.substring(2).trim());

		int digits = 0;
		while(digits < stripped.length() && digits < 9 && Character.isDigit(stripped.charAt(digits)))
			digits ++;
		if(digits > 0 && (stripped.startsWith(". ", digits) || stripped.startsWith(") ", digits)))
			return new ListItem(indent, true, Integer.parseInt(stripped.substring(0, digits)), stripped.substring(digits + 2).trim());
		return null;
	}

	/** @return	the text of an item of a list; the item of a task list ({@code [ ] text}, {@code [x] text}) starts with a check box. */
	private static String task(final String text){
		final boolean done = (text.startsWith("[x] ") || text.startsWith("[X] "));
		if(!done && !text.startsWith("[ ] "))
			return inline(text);

		return "<input type=\"checkbox\"" + (done? " checked": StringUtils.EMPTY) + "> " + inline(text.substring(4));
	}

	private static int list(final List<String> lines, final int start, final StringBuilder html){
		//the open lists, each with the indentation of its items
		final List<Integer> indents = new ArrayList<>();
		final List<Boolean> ordered = new ArrayList<>();
		int i = start;
		while(i < lines.size()){
			final ListItem item = listItem(lines.get(i));
			if(item == null){
				final String line = lines.get(i);
				//a continuation of the last item (indented text)
				if(!line.isBlank() && line.startsWith("  ") && !indents.isEmpty() && !startsBlock(lines, i)){
					html.append(' ').append(inline(line.strip()));
					i ++;
					continue;
				}
				//a paragraph of the item: a blank line, and then indented text
				if(line.isBlank() && !indents.isEmpty()){
					int next = i;
					while(next < lines.size() && lines.get(next).isBlank())
						next ++;
					if(next < lines.size() && lines.get(next).startsWith("  ") && listItem(lines.get(next)) == null && !startsBlock(lines, next)){
						html.append("<br><br>");
						i = next;
						continue;
					}
				}
				break;
			}

			if(indents.isEmpty()){
				open(item, indents, ordered, html);
			}
			else{
				while(!indents.isEmpty() && item.indent() < indents.getLast()){
					html.append("</li>");
					close(indents, ordered, html);
				}
				if(indents.isEmpty())
					open(item, indents, ordered, html);
				else if(item.indent() > indents.getLast())
					open(item, indents, ordered, html);
				else
					html.append("</li>\n");
			}
			html.append("<li>").append(task(item.text()));
			i ++;
		}
		while(!indents.isEmpty()){
			html.append("</li>");
			close(indents, ordered, html);
		}
		return i;
	}

	private static void open(final ListItem item, final List<Integer> indents, final List<Boolean> ordered, final StringBuilder html){
		indents.add(item.indent());
		ordered.add(item.ordered());
		//(a numbered list that does not start from 1 says where it starts)
		html.append(item.ordered()? (item.number() != 1? "<ol start=\"" + item.number() + "\">\n": "<ol>\n"): "<ul>\n");
	}

	private static void close(final List<Integer> indents, final List<Boolean> ordered, final StringBuilder html){
		indents.removeLast();
		html.append(ordered.removeLast()? "</ol>\n": "</ul>\n");
	}


	/* ======================================================================
	 *                          Tables
	 * ====================================================================== */

	private static boolean isTableStart(final List<String> lines, final int index){
		if(index + 1 >= lines.size() || !lines.get(index).strip().startsWith("|"))
			return false;

		final String separator = lines.get(index + 1).strip();
		return (separator.startsWith("|") && separator.contains("-") && StringUtils.containsOnly(separator, "|-: "));
	}

	private static int table(final List<String> lines, final int start, final StringBuilder html){
		html.append("<table border=\"1\" cellpadding=\"4\" cellspacing=\"0\">\n");
		final List<String> alignments = alignments(lines.get(start + 1));
		row(lines.get(start), "th", alignments, html);
		int i = start + 2;
		while(i < lines.size() && lines.get(i).strip().startsWith("|")){
			row(lines.get(i), "td", alignments, html);
			i ++;
		}
		html.append("</table>\n");
		return i;
	}

	/** @return	the alignment of each column ({@code left}, {@code center}, {@code right}, or empty), from the line of dashes under the headers. */
	private static List<String> alignments(final String separator){
		String content = separator.strip().substring(1);
		if(content.endsWith("|"))
			content = content.substring(0, content.length() - 1);

		final List<String> alignments = new ArrayList<>();
		for(final String cell : StringUtils.splitPreserveAllTokens(content, '|')){
			final String mark = cell.strip();
			final boolean left = mark.startsWith(":");
			final boolean right = mark.endsWith(":");
			alignments.add(left && right? "center": (right? "right": (left? "left": StringUtils.EMPTY)));
		}
		return alignments;
	}

	private static void row(final String line, final String cellTag, final List<String> alignments, final StringBuilder html){
		String content = line.strip();
		content = content.substring(1);
		if(content.endsWith("|"))
			content = content.substring(0, content.length() - 1);

		html.append("<tr>");
		//the cells are separated by '|', unless escaped
		final StringBuilder cell = new StringBuilder();
		int column = 0;
		for(int i = 0; i <= content.length(); i ++){
			final char c = (i < content.length()? content.charAt(i): '|');
			if(c == '\\' && i + 1 < content.length() && content.charAt(i + 1) == '|'){
				cell.append('|');
				i ++;
			}
			else if(c == '|'){
				final String alignment = (column < alignments.size()? alignments.get(column): StringUtils.EMPTY);
				html.append('<').append(cellTag).append(alignment.isEmpty()? StringUtils.EMPTY: " align=\"" + alignment + "\"")
					.append('>').append(inline(cell.toString().trim())).append("</").append(cellTag).append('>');
				cell.setLength(0);
				column ++;
			}
			else
				cell.append(c);
		}
		html.append("</tr>\n");
	}


	/* ======================================================================
	 *                          Inline
	 * ====================================================================== */

	/** @return	the text of a link as markup: an address inside it is only text. */
	/** @return	the index of the {@code ]} that closes the {@code [} at {@code open} (nested pairs and escaped brackets taken into account), -1 if none. */
	private static int matchingBracket(final String text, final int open){
		int depth = 0;
		for(int i = open; i < text.length(); i ++){
			final char c = text.charAt(i);
			if(c == '\\')
				i ++;
			else if(c == '[')
				depth ++;
			else if(c == ']' && -- depth == 0)
				return i;
		}
		return -1;
	}

	/** @return	the index of the {@code )} that closes the {@code (} at {@code open} (balanced pairs allowed in the address), -1 if none. */
	private static int matchingParenthesis(final String text, final int open){
		int depth = 0;
		for(int i = open; i < text.length(); i ++){
			final char c = text.charAt(i);
			if(c == '\\')
				i ++;
			else if(c == '(')
				depth ++;
			else if(c == ')' && -- depth == 0)
				return i;
		}
		return -1;
	}

	private static String inLink(final String text){
		NO_LINKS.set(Boolean.TRUE);
		try{
			return inline(text);
		}
		finally{
			NO_LINKS.remove();
		}
	}

	private static String inline(final String text){
		final StringBuilder out = new StringBuilder();
		final int length = text.length();
		int i = 0;
		while(i < length){
			final char c = text.charAt(i);

			if(c == '\\' && i + 1 < length && "\\`*[]()#|_-.!<>~".indexOf(text.charAt(i + 1)) >= 0){
				out.append(escape(String.valueOf(text.charAt(i + 1))));
				i += 2;
				continue;
			}
			if(c == '`'){
				final int end = text.indexOf('`', i + 1);
				if(end > i){
					out.append("<code>").append(escape(text.substring(i + 1, end))).append("</code>");
					i = end + 1;
					continue;
				}
			}
			if(c == '*' || c == '_'){
				final int next = emphasis(text, i, out);
				if(next > i){
					i = next;
					continue;
				}
			}
			if(c == '~' && text.startsWith("~~", i)){
				final int end = closingMark(text, "~~", i + 2, false);
				if(end > i + 2){
					out.append("<s>").append(inline(text.substring(i + 2, end))).append("</s>");
					i = end + 2;
					continue;
				}
			}
			if(c == '&'){
				final int end = entityEnd(text, i);
				if(end > i){
					//(an entity is already what the text means: written as it is)
					out.append(text, i, end);
					i = end;
					continue;
				}
			}
			if(c == '!' && text.startsWith("![", i)){
				final int close = text.indexOf("](", i + 2);
				final int end = (close > 0? text.indexOf(')', close + 2): -1);
				if(end > 0){
					final String address = mediaOrImageSource(text.substring(close + 2, end).trim());
					if(address == null)
						//(an image of a record that has no file: its description)
						out.append(escape(text.substring(i + 2, close)));
					else
						out.append("<img src=\"").append(attribute(address)).append("\" alt=\"")
							.append(attribute(text.substring(i + 2, close))).append("\">");
					i = end + 1;
					continue;
				}
			}
			if(c == HARD_BREAK){
				out.append("<br>");
				i ++;
				continue;
			}
			if(c == '=' && text.startsWith("==", i)){
				final int end = closingMark(text, "==", i + 2, false);
				if(end > i + 2){
					out.append("<span class=\"mark\">").append(inline(text.substring(i + 2, end))).append("</span>");
					i = end + 2;
					continue;
				}
			}
			if(c == '^' || (c == '~' && !text.startsWith("~~", i))){
				final int end = raisedEnd(text, i);
				if(end > i + 1){
					final String tag = (c == '^'? "sup": "sub");
					out.append('<').append(tag).append('>').append(inline(text.substring(i + 1, end))).append("</").append(tag).append('>');
					i = end + 1;
					continue;
				}
			}
			if(c == '$'){
				final int end = mathEnd(text, i);
				if(end > i){
					//(the math is shown as it is written, in the font of the code)
					out.append("<code>").append(escape(text.substring(i + 1, end))).append("</code>");
					i = end + 1;
					continue;
				}
			}
			if(c == ':'){
				final int end = text.indexOf(':', i + 1);
				if(end > i + 1 && end - i <= EMOJI_MAX){
					final String emoji = ReportEmoji.of(text.substring(i + 1, end));
					if(emoji != null){
						out.append(emoji);
						i = end + 1;
						continue;
					}
				}
			}
			if(c == '<'){
				final int link = angleLinkEnd(text, i, out);
				if(link > i){
					i = link;
					continue;
				}
				final int tag = htmlTagEnd(text, i, out);
				if(tag > i){
					i = tag;
					continue;
				}
			}
			if(c == 'h' && NO_LINKS.get() == null && (text.startsWith("http://", i) || text.startsWith("https://", i))
					&& (i == 0 || !(Character.isLetterOrDigit(text.charAt(i - 1)) || "/\"'=(".indexOf(text.charAt(i - 1)) >= 0))){
				int end = i;
				while(end < length && !Character.isWhitespace(text.charAt(end)) && "<>".indexOf(text.charAt(end)) < 0)
					end ++;
				//(a mark of punctuation after the address is not part of it)
				while(end > i && ".,;:!?)'\"".indexOf(text.charAt(end - 1)) >= 0)
					end --;
				if(end > i + 8){
					final String address = text.substring(i, end);
					out.append("<a href=\"").append(attribute(address)).append("\">").append(escape(address)).append("</a>");
					i = end;
					continue;
				}
			}
			if(c == '['){
				if(TIMECODES.get() != null && NO_LINKS.get() == null){
					final int timeEnd = Timecode.timecodeEnd(text, i);
					if(timeEnd > i){
						final String time = text.substring(i + 1, timeEnd - 1);
						out.append("<a href=\"").append(TIME_SCHEME).append(Timecode.parse(time)).append("\">[").append(escape(time)).append("]</a>");
						i = timeEnd;
						continue;
					}
				}
				final int reference = footnoteReference(text, i, out);
				if(reference > i){
					i = reference;
					continue;
				}
				final int close = matchingBracket(text, i);
				final int end = (close > 0 && close + 1 < length && text.charAt(close + 1) == '('? matchingParenthesis(text, close + 1): -1);
				if(end > 0){
					out.append("<a href=\"").append(escape(text.substring(close + 2, end).trim()).replace("\"", "&quot;")).append("\">")
						.append(inLink(text.substring(i + 1, close))).append("</a>");
					i = end + 1;
					continue;
				}
				final int definedLink = referenceLink(text, i, out);
				if(definedLink > i){
					i = definedLink;
					continue;
				}
			}

			out.append(escape(String.valueOf(c)));
			i ++;
		}
		return out.toString();
	}

	/** @return	where the text between two marks ({@code ^up^}, {@code ~down~}: no space inside) that opens at {@code start} ends (the closing mark), or -1. */
	private static int raisedEnd(final String text, final int start){
		final char mark = text.charAt(start);
		int end = start + 1;
		while(end < text.length() && text.charAt(end) != mark){
			if(Character.isWhitespace(text.charAt(end)))
				return -1;
			end ++;
		}
		return (end < text.length() && end > start + 1? end: -1);
	}

	/** @return	where the math between dollars that opens at {@code start} ends (the closing dollar), or -1: no space after the first, no space before the last, no digit after it. */
	private static int mathEnd(final String text, final int start){
		if(start + 1 >= text.length() || Character.isWhitespace(text.charAt(start + 1)) || text.charAt(start + 1) == '$')
			return -1;

		int end = text.indexOf('$', start + 1);
		while(end > 0 && (Character.isWhitespace(text.charAt(end - 1)) || end + 1 < text.length() && Character.isDigit(text.charAt(end + 1))))
			end = text.indexOf('$', end + 1);
		return (end > start + 1? end: -1);
	}

	/** Writes the link of an address between angle brackets ({@code <https://x.org>}); @return where it ends, or -1. */
	private static int angleLinkEnd(final String text, final int start, final StringBuilder out){
		if(!(text.startsWith("<http://", start) || text.startsWith("<https://", start) || text.startsWith("<mailto:", start)))
			return -1;

		final int end = text.indexOf('>', start + 1);
		if(end < 0 || StringUtils.containsAny(text.substring(start + 1, end), ' ', '<'))
			return -1;

		final String address = text.substring(start + 1, end);
		out.append("<a href=\"").append(attribute(address)).append("\">").append(escape(address)).append("</a>");
		return end + 1;
	}

	/** Writes the HTML tag of a few that a text can have ({@code <b>}, {@code <sup>}, {@code <br>}...) as it is; @return where it ends, or -1 if it is not one. */
	private static int htmlTagEnd(final String text, final int start, final StringBuilder out){
		final int end = text.indexOf('>', start + 1);
		if(end < 0 || end - start > 12)
			return -1;

		String body = text.substring(start + 1, end).strip();
		final boolean closing = body.startsWith("/");
		if(closing)
			body = body.substring(1).strip();
		if(body.endsWith("/"))
			body = body.substring(0, body.length() - 1).strip();
		final String name = body.toLowerCase(Locale.ROOT);
		if(!HTML_TAGS.contains(name))
			return -1;

		if("br".equals(name))
			out.append("<br>");
		else if("mark".equals(name))
			out.append(closing? "</span>": "<span class=\"mark\">");
		else
			out.append(closing? "</": "<").append(name).append('>');
		return end + 1;
	}

	/** @return	the text without the comments: what is between {@code <!--} and {@code -->} (also on several lines) and between two {@code %%}. */
	private static String withoutComments(final String markdown){
		if(!markdown.contains("<!--") && !markdown.contains("%%"))
			return markdown;

		//(what is in a fenced block of code is not a comment, and neither is what is between backticks)
		final StringBuilder result = new StringBuilder(markdown.length());
		final StringBuilder prose = new StringBuilder();
		boolean fenced = false;
		for(final String line : (Iterable<String>)markdown.lines()::iterator){
			if(isFence(line.strip())){
				if(!fenced){
					result.append(stripComments(prose.toString()));
					prose.setLength(0);
				}
				fenced = !fenced;
				result.append(line).append('\n');
			}
			else if(fenced)
				result.append(line).append('\n');
			else
				prose.append(line).append('\n');
		}
		return result.append(stripComments(prose.toString())).toString();
	}

	private static String stripComments(final String text){
		String result = text;
		if(result.contains("<!--"))
			result = withoutBetween(result, "<!--", "-->");
		if(result.contains("%%"))
			result = withoutBetween(result, "%%", "%%");
		return result;
	}

	private static boolean inInlineCode(final String text, final int index){
		final int lineStart = text.lastIndexOf('\n', index - 1) + 1;
		int backticks = 0;
		for(int i = lineStart; i < index; i ++)
			if(text.charAt(i) == '`')
				backticks ++;
		return (backticks % 2 == 1);
	}

	private static String withoutBetween(final String text, final String opening, final String closing){
		final StringBuilder sb = new StringBuilder(text.length());
		int start = 0;
		while(true){
			int open = text.indexOf(opening, start);
			//(an opening between backticks, on its line, is code)
			while(open >= 0 && inInlineCode(text, open))
				open = text.indexOf(opening, open + opening.length());
			final int close = (open >= 0? text.indexOf(closing, open + opening.length()): -1);
			if(open < 0 || close < 0)
				break;

			sb.append(text, start, open);
			start = close + closing.length();
		}
		return sb.append(text, start, text.length()).toString();
	}

	/** @return	the address of the link that has the label ({@code [id]: https://x.org}), or {@code null}. */
	private static String referenceTarget(final String label){
		final Footnotes footnotes = FOOTNOTES.get();
		return (footnotes != null? footnotes.reference(label): null);
	}

	/**
	 * Writes the link of a reference ({@code [text][id]}, {@code [text][]}) whose address is defined by a line {@code [id]: https://x.org}.
	 *
	 * @return	where the link ends, or -1 if it is not one.
	 */
	private static int referenceLink(final String text, final int start, final StringBuilder out){
		final int close = text.indexOf(']', start + 1);
		if(close < 0 || close + 1 >= text.length() || text.charAt(close + 1) != '[')
			return -1;

		final int end = text.indexOf(']', close + 2);
		if(end < 0)
			return -1;

		final String label = text.substring(start + 1, close);
		final String id = (end == close + 2? label: text.substring(close + 2, end));
		final String address = referenceTarget(id);
		if(address == null)
			return -1;

		out.append("<a href=\"").append(attribute(address)).append("\">").append(inline(label)).append("</a>");
		return end + 1;
	}

	/**
	 * Writes the emphasis that starts at {@code start} (a run of one to three asterisks or underscores: italic, bold, or bold and italic).
	 *
	 * @return	where the text goes on after the emphasis, or -1 if there is none (the mark is then a character like the others).
	 */
	private static int emphasis(final String text, final int start, final StringBuilder out){
		final char mark = text.charAt(start);
		final boolean word = (mark == '_');
		//(an underscore inside a word, as in snake_case, is not emphasis)
		if(word && start > 0 && Character.isLetterOrDigit(text.charAt(start - 1)))
			return -1;

		int run = 0;
		while(run < 3 && start + run < text.length() && text.charAt(start + run) == mark)
			run ++;
		for(int length = run; length >= 1; length --){
			final String marks = StringUtils.repeat(mark, length);
			final int end = closingMark(text, marks, start + length, word);
			if(end > start + length){
				final String inner = inline(text.substring(start + length, end));
				out.append(length == 3? "<b><i>": (length == 2? "<b>": "<i>")).append(inner)
					.append(length == 3? "</i></b>": (length == 2? "</b>": "</i>"));
				return end + length;
			}
		}
		return -1;
	}

	/**
	 * @param word	Whether the closing mark must not be followed by a letter or a digit (the underscores).
	 * @return	where the emphasis opened just before {@code from} ends, or -1: the text just after the opening mark and just before
	 * 	the closing one must not be a space (so that {@code 2 * 3 * 4} is not emphasis).
	 */
	private static int closingMark(final String text, final String mark, final int from, final boolean word){
		if(from >= text.length() || Character.isWhitespace(text.charAt(from)))
			return -1;

		int end = text.indexOf(mark, from);
		while(end > 0 && (Character.isWhitespace(text.charAt(end - 1))
				|| word && end + mark.length() < text.length() && Character.isLetterOrDigit(text.charAt(end + mark.length()))))
			end = text.indexOf(mark, end + mark.length());
		return end;
	}

	/** @return	where the entity that starts at {@code start} (an {@code &amp;}, an {@code &#233;}) ends, or -1 if it is not one. */
	private static int entityEnd(final String text, final int start){
		final int limit = Math.min(text.length(), start + 12);
		for(int i = start + 1; i < limit; i ++){
			final char c = text.charAt(i);
			if(c == ';')
				return (i > start + 1? i + 1: -1);
			if(!(Character.isLetterOrDigit(c) || (c == '#' && i == start + 1)))
				return -1;
		}
		return -1;
	}

	/**
	 * @return	the address of an image as the page can load it: a path of the disk ({@code C:/pics/a.png}, {@code /home/me/a.png}) becomes a
	 * 	{@code file:} address (the page has no folder to resolve it from), any other address is left as it is.
	 */
	static String imageSource(final String source){
		final String path = source.replace('\\', '/');
		if(path.length() > 2 && Character.isLetter(path.charAt(0)) && path.charAt(1) == ':' && path.charAt(2) == '/')
			return "file:///" + path;
		if(path.startsWith("/") && !path.startsWith("//"))
			return "file://" + path;
		return source;
	}

	/** @return	the address of an image: the file of the media record that {@code flef:M12} says, or the address of an image as {@link #imageSource}; {@code null} if the record has none. */
	private static String mediaOrImageSource(final String source){
		if(!source.startsWith("flef:"))
			return imageSource(source);

		final Function<String, String> mediaAddress = MEDIA_ADDRESS.get();
		return (mediaAddress != null? mediaAddress.apply(source.substring(5)): null);
	}

	/** @return	the text as the value of an attribute. */
	private static String attribute(final String text){
		return escape(text).replace("\"", "&quot;");
	}

	/** The text without the Markdown marks of the inline elements. */
	private static String plainText(final String text){
		return StringUtils.replaceChars(text, "`*", null);
	}

	private static String escape(final String text){
		return StringUtils.replaceEach(text, new String[]{"&", "<", ">"}, new String[]{"&amp;", "&lt;", "&gt;"});
	}

}
