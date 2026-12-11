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
package io.github.mtrevisan.reports;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


/**
 * The text of a report as the renderers that write markup (XHTML, HTML) and the ones that write styled runs (PDF, Word) need it: the escaping, the
 * inline Markdown, the protocol links.
 * <p>
 * The inline marks are: {@code `code`}; {@code **bold**} and {@code __bold__}; {@code *italic*} and {@code _italic_}; {@code ***both***};
 * {@code ~~strikethrough~~}; {@code ==highlight==}; {@code ^superscript^} and {@code ~subscript~} (without spaces); the internal links
 * {@code [text](@id@)}; the links to an address ({@code [text](https://...)}, {@code <https://...>} and an address alone); and the break of a
 * line, that is the character {@value #LINE_BREAK} in the text. A mark that is not closed, or whose text is not attached to the mark, is a literal
 * ({@code *1850} is not an italic).
 * </p>
 */
public final class ReportMarkup{

	/** The character that is a break of the line in the text of a paragraph (the line of a paragraph is a break only when the text says it). */
	public static final char LINE_BREAK = '\u2028';

	private static final String PARAGRAPH_SEPARATOR = "\n\n";

	private static final Pattern INLINE_CODE = Pattern.compile("`([^`]+?)`");
	/**
	 * The italic is a pair of asterisks attached to the words: the opening one is not preceded by a letter, a digit or an asterisk and is
	 * followed by a non-space, the closing one is preceded by a non-space and is not followed by a letter, a digit or an asterisk.
	 * So a lone {@code *1850} (born) is never an opening, and {@code *1850 ... *1852} is not an italic.
	 */
	private static final Pattern ITALIC = Pattern.compile("(?<![\\p{L}\\p{N}*])\\*(?![\\s*])([^*]+?)(?<![\\s*])\\*(?![\\p{L}\\p{N}*])");
	private static final Pattern BOLD = Pattern.compile("(?<![\\p{L}\\p{N}*])\\*\\*(?![\\s*])(.+?)(?<![\\s*])\\*\\*(?![\\p{L}\\p{N}*])");
	private static final Pattern BOLD_ITALIC = Pattern.compile("(?<![\\p{L}\\p{N}*])\\*\\*\\*(?![\\s*])(.+?)(?<![\\s*])\\*\\*\\*(?![\\p{L}\\p{N}*])");
	/** The underscores are emphasis only at the edge of a word ({@code snake_case_name} is not). */
	private static final Pattern ITALIC_UNDERSCORE = Pattern.compile("(?<![\\p{L}\\p{N}_])_(?![\\s_])([^_]+?)(?<![\\s_])_(?![\\p{L}\\p{N}_])");
	private static final Pattern BOLD_UNDERSCORE = Pattern.compile("(?<![\\p{L}\\p{N}_])__(?![\\s_])(.+?)(?<![\\s_])__(?![\\p{L}\\p{N}_])");
	private static final Pattern BOLD_ITALIC_UNDERSCORE = Pattern.compile("(?<![\\p{L}\\p{N}_])___(?![\\s_])(.+?)(?<![\\s_])___(?![\\p{L}\\p{N}_])");
	private static final Pattern STRIKE = Pattern.compile("~~(?=\\S)(.+?)(?<=\\S)~~");
	private static final Pattern HIGHLIGHT = Pattern.compile("==(?=\\S)(.+?)(?<=\\S)==");
	/** A superscript that holds an internal link ({@code ^[1](@FN1@)^}: the number of a footnote): it is looked for before the links. */
	private static final Pattern SUPERSCRIPT_LINK = Pattern.compile("\\^(\\[[^\\]]+?\\]\\(@[A-Za-z]+\\d+@\\))\\^");
	private static final Pattern SUPERSCRIPT = Pattern.compile("\\^([^\\^\\s]+?)\\^");
	private static final Pattern SUBSCRIPT = Pattern.compile("(?<!~)~(?!~)([^~\\s]+?)(?<!~)~(?!~)");
	/** A record reference with the space that precedes it. */
	private static final Pattern RECORD_ID_WITH_SPACE = Pattern.compile("\\s*\\[[A-Za-z]+\\d+\\]");
	/** A record reference such as {@code [I12]} inside the text of a heading. */
	private static final Pattern RECORD_ID = Pattern.compile("\\[([A-Za-z]+\\d+)\\]");
	/** The protocol's internal link {@code [text](@id@)}. */
	private static final Pattern INTERNAL_LINK = Pattern.compile("\\[((?:[^\\[\\]]|\\[[^\\]]*\\])+?)\\]\\(@([A-Za-z]+\\d+)@\\)");
	/** A link to an address: {@code [text](https://...)}. */
	private static final Pattern EXTERNAL_LINK = Pattern.compile("\\[([^\\]]+?)\\]\\(((?:https?://|mailto:)[^)\\s]+)\\)");
	/** An address between angle brackets: {@code <https://...>}. */
	private static final Pattern ANGLE_LINK = Pattern.compile("<((?:https?://|mailto:)[^>\\s]+)>");
	/** An address alone, that does not end with a punctuation mark. */
	private static final Pattern BARE_LINK = Pattern.compile("(?<![\\p{L}\\p{N}/\"'=(<\\[])(https?://[^\\s<>\\]]*[^\\s<>\\].,;:!?)'\"])");

	/** The kinds of inline mark, in the order they are looked for (a mark that holds the others is before them). */
	private enum Kind{
		INTERNAL, URL_TEXT, URL_ANGLE, URL_BARE, STRIKE, HIGHLIGHT, SUPERSCRIPT, SUBSCRIPT, BOLD_ITALIC, BOLD, ITALIC
	}

	/**
	 * @param pattern	What marks the text.
	 * @param kind	The kind of mark.
	 * @param trigger	A text that the text must contain for the pattern to match (the pattern is not run otherwise: most of the text of a
	 * 	report has no mark, and running fifteen regular expressions on each paragraph was more than half of the time of the PDF of a big file).
	 */
	private record Stage(Pattern pattern, Kind kind, String trigger){}

	private static final List<Stage> STAGES = List.of(
		new Stage(SUPERSCRIPT_LINK, Kind.SUPERSCRIPT, "^"), new Stage(INTERNAL_LINK, Kind.INTERNAL, "](@"),
		new Stage(EXTERNAL_LINK, Kind.URL_TEXT, "]("), new Stage(ANGLE_LINK, Kind.URL_ANGLE, "<"),
		new Stage(BARE_LINK, Kind.URL_BARE, "http"), new Stage(STRIKE, Kind.STRIKE, "~~"), new Stage(HIGHLIGHT, Kind.HIGHLIGHT, "=="),
		new Stage(SUPERSCRIPT, Kind.SUPERSCRIPT, "^"), new Stage(SUBSCRIPT, Kind.SUBSCRIPT, "~"), new Stage(BOLD_ITALIC, Kind.BOLD_ITALIC, "***"),
		new Stage(BOLD_ITALIC_UNDERSCORE, Kind.BOLD_ITALIC, "___"), new Stage(BOLD, Kind.BOLD, "**"), new Stage(BOLD_UNDERSCORE, Kind.BOLD, "__"),
		new Stage(ITALIC, Kind.ITALIC, "*"), new Stage(ITALIC_UNDERSCORE, Kind.ITALIC, "_"));


	private ReportMarkup(){}


	/** @return	Whether XML can carry the code point (the control characters, the lone surrogates and U+FFFE/U+FFFF cannot). */
	private static boolean isXmlChar(final int cp){
		return (cp == 0x9 || cp == 0xA || cp == 0xD || cp >= 0x20 && cp <= 0xD7FF || cp >= 0xE000 && cp <= 0xFFFD
			|| cp >= 0x10000 && cp <= 0x10FFFF);
	}

	/**
	 * Drops the characters that XML cannot carry, without escaping anything (for the text that a library escapes by itself).
	 *
	 * @param text	The text (can be {@code null}).
	 * @return	The text, empty for {@code null}.
	 */
	public static String withoutInvalidXmlChars(final String text){
		if(text == null)
			return "";

		final StringBuilder sb = new StringBuilder(text.length());
		text.codePoints()
			.filter(ReportMarkup::isXmlChar)
			.forEach(sb::appendCodePoint);
		return sb.toString();
	}

	/**
	 * Escapes the text for XML and HTML, dropping the characters that XML cannot carry.
	 *
	 * @param text	The text (can be {@code null}).
	 * @return	The escaped text, empty for {@code null}.
	 */
	public static String escape(final String text){
		if(text == null)
			return "";

		final StringBuilder sb = new StringBuilder(text.length() + 16);
		text.codePoints()
			.filter(ReportMarkup::isXmlChar)
			.forEach(cp -> {
				switch(cp){
					case '&' -> sb.append("&amp;");
					case '<' -> sb.append("&lt;");
					case '>' -> sb.append("&gt;");
					case '"' -> sb.append("&quot;");
					default -> sb.appendCodePoint(cp);
				}
			});
		return sb.toString();
	}

	/**
	 * Turns the inline Markdown (see the class) and the internal links into markup, escaping the text.
	 *
	 * @param text	The text (can be {@code null}).
	 * @param linkTarget	Gives the address of the page that has the record whose identifier is passed ({@code "chapter-002.html#I1"});
	 * 	can be {@code null} or return {@code null} if there is none, and then the link is only its text.
	 * @return	The markup.
	 */
	public static String inline(final String text, final UnaryOperator<String> linkTarget){
		final StringBuilder sb = new StringBuilder((text == null? 0: text.length()) + 16);
		for(final Span span : spans(text)){
			if(span.lineBreak()){
				sb.append("<br/>");
				continue;
			}

			String markup = escape(span.text());
			if(span.code())
				markup = "<code>" + markup + "</code>";
			if(span.bold())
				markup = "<b>" + markup + "</b>";
			if(span.italic())
				markup = "<i>" + markup + "</i>";
			if(span.strike())
				markup = "<s>" + markup + "</s>";
			if(span.highlight())
				markup = "<mark>" + markup + "</mark>";
			if(span.superscript())
				markup = "<sup>" + markup + "</sup>";
			if(span.subscript())
				markup = "<sub>" + markup + "</sub>";
			final String target = (span.link() != null? (linkTarget != null? linkTarget.apply(span.link()): null): span.url());
			if(target != null)
				markup = "<a href=\"" + escape(target) + "\">" + markup + "</a>";
			sb.append(markup);
		}
		return sb.toString();
	}

	/**
	 * A run of text with the same style.
	 *
	 * @param text	The text, without the Markdown marks.
	 * @param bold	Whether it is bold.
	 * @param italic	Whether it is italic.
	 * @param code	Whether it is a code span (monospaced).
	 * @param strike	Whether it is struck through.
	 * @param superscript	Whether it is raised.
	 * @param subscript	Whether it is lowered.
	 * @param highlight	Whether it is highlighted.
	 * @param lineBreak	Whether it is a break of the line (it has no text).
	 * @param link	The identifier of the record the text links to ({@code "I12"}), or {@code null}.
	 * @param url	The address the text links to ({@code "https://..."}), or {@code null}.
	 */
	public record Span(String text, boolean bold, boolean italic, boolean code, boolean strike, boolean superscript, boolean subscript,
			boolean highlight, boolean lineBreak, String link, String url){

		/** A run with the styles of the first Markdown (bold, italic, code), that links to a record or to nothing. */
		public Span(final String text, final boolean bold, final boolean italic, final boolean code, final String link){
			this(text, bold, italic, code, false, false, false, false, false, link, null);
		}

	}

	/** The styles of a run while the text is split. */
	private record Style(boolean bold, boolean italic, boolean strike, boolean superscript, boolean subscript, boolean highlight, String link,
			String url){

		static final Style PLAIN = new Style(false, false, false, false, false, false, null, null);

		boolean linked(){
			return (link != null || url != null);
		}

	}


	/**
	 * Splits a text with inline Markdown in runs of text with the same style, with the same rules of {@link #inline(String, UnaryOperator)}
	 * (so a lone {@code *1850} is not an italic), for the renderers that do not write markup.
	 *
	 * @param text	The text (can be {@code null}).
	 * @return	The runs, in order; empty for a {@code null} or empty text.
	 */
	public static List<Span> spans(final String text){
		final List<Span> spans = new ArrayList<>();
		if(text == null || text.isEmpty())
			return spans;

		if(text.indexOf('`') < 0){
			split(text, Style.PLAIN, 0, spans);
			return spans;
		}

		final Matcher code = INLINE_CODE.matcher(text);
		int start = 0;
		while(code.find()){
			split(text.substring(start, code.start()), Style.PLAIN, 0, spans);
			spans.add(new Span(code.group(1), false, false, true, false, false, false, false, false, null, null));
			start = code.end();
		}
		split(text.substring(start), Style.PLAIN, 0, spans);
		return spans;
	}

	/** Looks for the marks of the stage in the text: what is between them is split by the next stages, what they hold has their style. */
	private static void split(final String text, final Style style, final int stage, final List<Span> spans){
		if(text.isEmpty())
			return;
		if(stage == STAGES.size()){
			literal(text, style, spans);
			return;
		}

		final Stage current = STAGES.get(stage);
		//(a link inside the text of a link is only text; a mark that the text cannot have is not looked for)
		if(!text.contains(current.trigger()) || style.linked() && current.kind().ordinal() <= Kind.URL_BARE.ordinal()){
			split(text, style, stage + 1, spans);
			return;
		}

		final Matcher matcher = current.pattern().matcher(text);
		int start = 0;
		while(matcher.find()){
			split(text.substring(start, matcher.start()), style, stage + 1, spans);
			final String content = matcher.group(1);
			split(content, styled(style, current.kind(), matcher), stage + 1, spans);
			start = matcher.end();
		}
		split(text.substring(start), style, stage + 1, spans);
	}

	private static Style styled(final Style style, final Kind kind, final Matcher matcher){
		return switch(kind){
			case INTERNAL -> new Style(style.bold(), style.italic(), style.strike(), style.superscript(), style.subscript(), style.highlight(),
				matcher.group(2), null);
			case URL_TEXT -> new Style(style.bold(), style.italic(), style.strike(), style.superscript(), style.subscript(), style.highlight(),
				null, matcher.group(2));
			case URL_ANGLE, URL_BARE -> new Style(style.bold(), style.italic(), style.strike(), style.superscript(), style.subscript(),
				style.highlight(), null, matcher.group(1));
			case STRIKE -> new Style(style.bold(), style.italic(), true, style.superscript(), style.subscript(), style.highlight(),
				style.link(), style.url());
			case HIGHLIGHT -> new Style(style.bold(), style.italic(), style.strike(), style.superscript(), style.subscript(), true,
				style.link(), style.url());
			case SUPERSCRIPT -> new Style(style.bold(), style.italic(), style.strike(), true, false, style.highlight(), style.link(), style.url());
			case SUBSCRIPT -> new Style(style.bold(), style.italic(), style.strike(), false, true, style.highlight(), style.link(), style.url());
			case BOLD_ITALIC -> new Style(true, true, style.strike(), style.superscript(), style.subscript(), style.highlight(), style.link(),
				style.url());
			case BOLD -> new Style(true, style.italic(), style.strike(), style.superscript(), style.subscript(), style.highlight(), style.link(),
				style.url());
			case ITALIC -> new Style(style.bold(), true, style.strike(), style.superscript(), style.subscript(), style.highlight(), style.link(),
				style.url());
		};
	}

	/** The text with no mark: the breaks of the line are runs of their own. */
	private static void literal(final String text, final Style style, final List<Span> spans){
		int start = 0;
		int index;
		while((index = text.indexOf(LINE_BREAK, start)) >= 0){
			addSpan(spans, text.substring(start, index), style);
			spans.add(new Span("", false, false, false, false, false, false, false, true, null, null));
			start = index + 1;
		}
		addSpan(spans, text.substring(start), style);
	}

	private static void addSpan(final List<Span> spans, final String text, final Style style){
		if(!text.isEmpty())
			spans.add(new Span(text, style.bold(), style.italic(), false, style.strike(), style.superscript(), style.subscript(), style.highlight(),
				false, style.link(), style.url()));
	}

	/**
	 * @param text	The text (can be {@code null}).
	 * @return	The text without the Markdown and link syntax, for the titles; the asterisks that are not a Markdown mark ({@code *1850}) stay, and a
	 * 	break of the line is a space.
	 */
	public static String plain(final String text){
		if(text == null)
			return "";

		final StringBuilder sb = new StringBuilder(text.length());
		for(final Span span : spans(text))
			sb.append(span.lineBreak()? " ": span.text());
		return sb.toString()
			.strip();
	}

	/**
	 * @param text	The text of a quote (can be {@code null}).
	 * @return	The paragraphs of the text (separated by an empty line), stripped, without the blank ones.
	 */
	public static List<String> paragraphs(final String text){
		final List<String> paragraphs = new ArrayList<>();
		if(text == null)
			return paragraphs;

		int from = 0;
		while(from <= text.length()){
			int end = text.indexOf(PARAGRAPH_SEPARATOR, from);
			if(end < 0)
				end = text.length();
			final String paragraph = text.substring(from, end)
				.strip();
			if(!paragraph.isEmpty())
				paragraphs.add(paragraph);
			from = end + PARAGRAPH_SEPARATOR.length();
		}
		return paragraphs;
	}

	/**
	 * @param text	The text of a heading (can be {@code null}).
	 * @return	The text without the record references ({@code [I12]}) and the space before them.
	 */
	public static String withoutRecordIds(final String text){
		if(text == null)
			return "";

		return RECORD_ID_WITH_SPACE.matcher(text)
			.replaceAll("")
			.strip();
	}

	/**
	 * @param text	The text of a heading (can be {@code null}).
	 * @return	The record references ({@code [I12]}) it contains, in order and without duplicates.
	 */
	public static List<String> recordIds(final String text){
		final List<String> ids = new ArrayList<>();
		final Matcher matcher = RECORD_ID.matcher(text == null? "": text);
		while(matcher.find())
			if(!ids.contains(matcher.group(1)))
				ids.add(matcher.group(1));
		return ids;
	}

	/** The state of an item of a list that is a task ({@code [ ] text}, {@code [x] text}): not a task, to do, done. */
	public enum Task{
		NONE, OPEN, DONE
	}

	/**
	 * @param item	The text of an item of a list (can be {@code null}).
	 * @return	Whether the item is a task, and if it is done.
	 */
	public static Task taskOf(final String item){
		if(item == null)
			return Task.NONE;
		if(item.startsWith("[ ] "))
			return Task.OPEN;
		return (item.startsWith("[x] ") || item.startsWith("[X] ")? Task.DONE: Task.NONE);
	}

	/** @return	The text of an item of a list without the mark of a task ({@code [ ] }, {@code [x] }), if it has one. */
	public static String withoutTask(final String item){
		return (taskOf(item) == Task.NONE? (item == null? "": item): item.substring(4));
	}

	/** The character that begins an item of a nested list of bullets, one for each level it is in (the items of the first level have none). */
	public static final char NESTED_BULLET = '\t';
	/** The character that begins an item of a nested numbered list, one for each level it is in. */
	public static final char NESTED_NUMBERED = '\u000B';

	/** @return	How deep an item of a list is: the number of nesting characters it begins with ({@code 0} for the first level). */
	public static int depthOf(final String item){
		int depth = 0;
		while(item != null && depth < item.length() && (item.charAt(depth) == NESTED_BULLET || item.charAt(depth) == NESTED_NUMBERED))
			depth ++;
		return depth;
	}

	/** @return	The text of an item of a list without the nesting characters. */
	public static String withoutDepth(final String item){
		return (item == null? "": item.substring(depthOf(item)));
	}

	/**
	 * @param item	An item of a list.
	 * @param level	A level of the list ({@code 1} is the first one under the first level).
	 * @param topLevelOrdered	Whether the list of the first level is numbered.
	 * @return	Whether the list the item is in at the level is numbered.
	 */
	public static boolean orderedAt(final String item, final int level, final boolean topLevelOrdered){
		return (level <= 0? topLevelOrdered: item.charAt(level - 1) == NESTED_NUMBERED);
	}

	/**
	 * The markup of a list whose items can be nested (see {@link #depthOf(String)}): the lists inside the items they belong to.
	 *
	 * @param items	The items.
	 * @param ordered	Whether the list of the first level is numbered.
	 * @param start	The number of the first item of the list of the first level.
	 * @param itemMarkup	Gives the markup of the text of an item (without its nesting characters).
	 */
	public static String listMarkup(final List<String> items, final boolean ordered, final int start, final UnaryOperator<String> itemMarkup){
		final StringBuilder sb = new StringBuilder();
		int current = -1;
		String previous = null;
		for(final String item : items){
			final int depth = depthOf(item);
			while(current > depth){
				sb.append(orderedAt(previous, current, ordered)? "</li></ol>": "</li></ul>");
				current --;
			}
			if(current == depth)
				sb.append("</li>");
			while(current < depth){
				current ++;
				final boolean numbered = orderedAt(item, current, ordered);
				sb.append(numbered? (current == 0 && start != 1? "<ol start=\"" + start + "\">": "<ol>"): "<ul>");
			}
			sb.append("<li>").append(itemMarkup.apply(withoutDepth(item)));
			previous = item;
		}
		while(current >= 0){
			sb.append(orderedAt(previous, current, ordered)? "</li></ol>": "</li></ul>");
			current --;
		}
		return sb.toString();
	}

}
