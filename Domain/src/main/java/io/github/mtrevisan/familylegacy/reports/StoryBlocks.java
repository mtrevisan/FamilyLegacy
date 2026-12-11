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

import io.github.mtrevisan.reports.ReportMarkup;
import io.github.mtrevisan.reports.ReportSection;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


/**
 * The text of a story as the blocks of a report. A story is prose, so a line break is not a break: the lines of a paragraph are joined (a
 * paragraph with a line break would be preformatted, without its inline Markdown), and a blank line starts another paragraph; except that two
 * spaces, or a backslash, at the end of a line are a break.
 * <p>
 * A story in Markdown has, besides the paragraphs, the headings ({@code # Title}, or a line underlined with {@code ===} or {@code ---}), the
 * lists ({@code - item}, {@code 1. item}, {@code 1) item}; a numbered one is a numbered list, that starts from its first number), the horizontal
 * rules ({@code ---}, {@code * * *}), the tables ({@code | a | b |}, with an optional line of dashes after the headers, whose colons are the
 * alignment of the columns), the block quotes ({@code > text}), the definitions ({@code Term} and, under it, {@code : definition}), the blocks of
 * code (fenced, or indented by four spaces) and of math ({@code $$}: LaTeX, typeset as an image; code if it is not valid), and an image alone in a paragraph
 * ({@code ![alt](file)}, when the file is there); the comments are not in the report. The inline marks are left to the renderers.
 */
final class StoryBlocks{

	private static final int MAX_HEADING_LEVEL = 6;
	private static final Pattern HEADING = Pattern.compile("(#{1,6})\\s+(.+?)(?:\\s+#+)?");
	private static final Pattern BULLET = Pattern.compile("[-*+]\\s+(.+)");
	private static final Pattern ORDERED = Pattern.compile("(\\d{1,9})[.)]\\s+(.+)");
	/** Three or more dashes, asterisks or underscores, that can have spaces between them. */
	private static final Pattern RULE = Pattern.compile("(?:-\\s*){3,}|(?:\\*\\s*){3,}|(?:_\\s*){3,}");
	private static final Pattern DELIMITER = Pattern.compile(":?-{1,}:?");
	/** An image alone in a paragraph: {@code ![alt](address)}. */
	private static final Pattern IMAGE = Pattern.compile("!\\[([^\\]]*)\\]\\(([^)\\s]+)(?:\\s+\"[^\"]*\")?\\)");
	private static final char TABLE_MARK = '|';
	private static final char QUOTE_MARK = '>';
	private static final String FENCE_BACKTICKS = "```";
	private static final String FENCE_TILDES = "~~~";
	private static final String MATH = "$$";


	private StoryBlocks(){}


	/**
	 * What is being written while the lines are read: a paragraph, a list, a table, a quote, a definition.
	 */
	private static final class Pending{

		private final Predicate<Path> imageAllowed;
		private final List<ReportSection> blocks = new ArrayList<>();
		private final List<String> paragraph = new ArrayList<>();
		private final List<String> items = new ArrayList<>();
		private boolean ordered;
		private int start = 1;
		/** The indentation and the kind (numbered or not) of the lists that are open, from the first level inwards. */
		private final List<Integer> indents = new ArrayList<>();
		private final List<Boolean> kinds = new ArrayList<>();
		/** Whether the next line that goes on an item is a paragraph of its own (a blank line was before it). */
		private boolean paragraphInItem;
		private final List<String> table = new ArrayList<>();
		private final List<String> quote = new ArrayList<>();


		Pending(final Predicate<Path> imageAllowed){
			this.imageAllowed = imageAllowed;
		}

		void flush(){
			flushParagraph();
			flushItems();
			flushTable();
			flushQuote();
		}

		void flushParagraph(){
			if(paragraph.isEmpty())
				return;

			final String text = String.join(StringUtils.EMPTY, paragraph).strip();
			paragraph.clear();
			final ReportSection image = imageOf(text, imageAllowed);
			blocks.add(image != null? image: new ReportSection.Paragraph(text));
		}

		/** Adds a line to the paragraph; the break of the line, if the line has one, is kept. */
		void addToParagraph(final String line){
			final boolean hardBreak = (line.endsWith("  ") || line.endsWith(String.valueOf((char)92)));
			String text = line.strip();
			if(line.endsWith(String.valueOf((char)92)))
				text = Strings.CS.removeEnd(text, String.valueOf((char)92)).stripTrailing();
			if(!paragraph.isEmpty() && !paragraph.getLast().endsWith(String.valueOf(ReportMarkup.LINE_BREAK)))
				paragraph.add(StringUtils.SPACE);
			paragraph.add(text);
			if(hardBreak)
				paragraph.add(String.valueOf(ReportMarkup.LINE_BREAK));
		}

		/**
		 * Puts an item in the lists that are open: a list inside the item before it if it is indented more, the list of a shallower level if it is less.
		 *
		 * @return	The level of the item: {@code 0} for the first.
		 */
		int levelOf(final int indent, final boolean numbered){
			while(!indents.isEmpty() && indents.getLast() > indent){
				indents.removeLast();
				kinds.removeLast();
			}
			if(indents.isEmpty() || indents.getLast() < indent){
				indents.add(indent);
				kinds.add(numbered);
			}
			else
				kinds.set(kinds.size() - 1, numbered);
			return indents.size() - 1;
		}

		/** @return	What an item of a level begins with: a character for each level inwards that tells if its list is numbered. */
		String prefixOf(final int level){
			final StringBuilder prefix = new StringBuilder(level);
			for(int i = 1; i <= level; i ++)
				prefix.append(kinds.get(i)? ReportMarkup.NESTED_NUMBERED: ReportMarkup.NESTED_BULLET);
			return prefix.toString();
		}

		void flushItems(){
			indents.clear();
			kinds.clear();
			paragraphInItem = false;
			if(items.isEmpty())
				return;

			blocks.add(ordered? new ReportSection.NumberedList(List.copyOf(items), start): new ReportSection.BulletList(List.copyOf(items)));
			items.clear();
		}

		/** A table: the first line has the headers, the second (if it is made of dashes) separates them from the rows, and has the alignments. */
		void flushTable(){
			if(table.isEmpty())
				return;

			final List<List<String>> rows = new ArrayList<>(table.size());
			for(final String line : table)
				rows.add(cellsOf(line));
			final boolean headed = (rows.size() > 1 && rows.get(1).stream().allMatch(cell -> DELIMITER.matcher(cell).matches()));
			if(headed){
				final List<String> alignments = new ArrayList<>(rows.get(1).size());
				for(final String cell : rows.get(1))
					alignments.add(cell.startsWith(":") && cell.endsWith(":")? "center": (cell.endsWith(":")? "right": (cell.startsWith(":")? "left": "")));
				blocks.add(new ReportSection.Table(rows.getFirst(), List.copyOf(rows.subList(2, rows.size())), alignments));
			}
			else
				blocks.add(new ReportSection.Table(List.of(), List.copyOf(rows)));
			table.clear();
		}

		/** A quote: the lines are one paragraph, an empty line of the quote starts another. */
		void flushQuote(){
			if(quote.isEmpty())
				return;

			final StringBuilder text = new StringBuilder();
			for(final String line : quote){
				if(line.isBlank())
					text.append("\n\n");
				else{
					if(!text.isEmpty() && !text.toString().endsWith("\n\n"))
						text.append(' ');
					text.append(line.strip());
				}
			}
			final String quoted = text.toString().strip();
			if(!quoted.isEmpty())
				blocks.add(new ReportSection.Quote(quoted));
			quote.clear();
		}

	}


	/**
	 * @param text	The text of the story.
	 * @param markdown	Whether the text is in Markdown (it has the headings, the lists and the rules) or is plain (only paragraphs).
	 * @param titleLevel	The level of the heading of the story.
	 * @param titled	Whether the story has a heading: then the headings of its text are under it, otherwise they take its place.
	 * @return	The blocks of the story's text, in order (empty if the text is).
	 */
	static List<ReportSection> parse(final String text, final boolean markdown, final int titleLevel, final boolean titled){
		return parse(text, markdown, titleLevel, titled, file -> false);
	}

	/**
	 * @param imageAllowed	Tells whether a file can be embedded as an image of the story (the files of the {@code Media} records of the model): a
	 * 	path written in a story is never trusted by itself, or a file received from someone else would read the local files into the report.
	 * @see #parse(String, boolean, int, boolean)
	 */
	static List<ReportSection> parse(final String text, final boolean markdown, final int titleLevel, final boolean titled,
			final Predicate<Path> imageAllowed){
		final Pending pending = new Pending(imageAllowed);
		final int headingBase = (titled? titleLevel: titleLevel - 1);
		final String source = Strings.CS.replace(StringUtils.defaultString(text), "\r\n", "\n");
		final String[] lines = StringUtils.splitPreserveAllTokens((markdown? withoutComments(source): source), '\n');

		for(int i = 0; i < lines.length; i ++){
			final String line = lines[i];
			final String stripped = line.strip();
			if(stripped.isEmpty()){
				//(a blank line and then an indented text, in a list: another paragraph of the item)
				if(markdown && !pending.items.isEmpty() && continuesItem(lines, i)){
					pending.paragraphInItem = true;
					continue;
				}
				pending.flush();
				continue;
			}
			if(!markdown){
				//(a plain text has no marks: its lines are joined)
				if(!pending.paragraph.isEmpty())
					pending.paragraph.add(StringUtils.SPACE);
				pending.paragraph.add(stripped);
				continue;
			}

			//the code and the math are preformatted: they are kept as they are, in a paragraph that has more than a line
			if(stripped.startsWith(FENCE_BACKTICKS) || stripped.startsWith(FENCE_TILDES)){
				pending.flush();
				final String fence = stripped.substring(0, 3);
				final List<String> code = new ArrayList<>();
				i ++;
				while(i < lines.length && !lines[i].strip().startsWith(fence)){
					code.add(lines[i]);
					i ++;
				}
				addPreformatted(pending, code);
				continue;
			}
			if(stripped.startsWith(MATH)){
				pending.flush();
				final List<String> math = new ArrayList<>();
				final String rest = stripped.substring(2).strip();
				if(rest.length() > 2 && rest.endsWith(MATH))
					math.add(rest.substring(0, rest.length() - 2).strip());
				else{
					if(!rest.isEmpty())
						math.add(rest);
					i ++;
					while(i < lines.length && !lines[i].strip().startsWith(MATH)){
						math.add(lines[i]);
						i ++;
					}
				}
				//(typeset if it is valid LaTeX, otherwise left as code)
				final String formula = String.join("\n", math).strip();
				final ReportSection typeset = (formula.isEmpty()? null: MathImages.of(formula));
				if(typeset != null)
					pending.blocks.add(typeset);
				else
					addPreformatted(pending, math);
				continue;
			}
			if((line.startsWith("    ") || line.startsWith("\t")) && pending.paragraph.isEmpty() && pending.items.isEmpty()
					&& pending.table.isEmpty() && pending.quote.isEmpty()){
				final List<String> code = new ArrayList<>();
				while(i < lines.length && (lines[i].startsWith("    ") || lines[i].startsWith("\t") || lines[i].isBlank() && i + 1 < lines.length
						&& (lines[i + 1].startsWith("    ") || lines[i + 1].startsWith("\t")))){
					code.add(lines[i].startsWith("\t")? lines[i].substring(1): (lines[i].startsWith("    ")? lines[i].substring(4): lines[i]));
					i ++;
				}
				i --;
				addPreformatted(pending, code);
				continue;
			}

			//(a table and a quote go on while their lines do)
			if(stripped.charAt(0) == TABLE_MARK){
				pending.flushParagraph();
				pending.flushItems();
				pending.flushQuote();
				pending.table.add(stripped);
				continue;
			}
			if(stripped.charAt(0) == QUOTE_MARK){
				pending.flushParagraph();
				pending.flushItems();
				pending.flushTable();
				pending.quote.add(StringUtils.stripStart(stripped, QUOTE_MARK + " \t"));
				continue;
			}
			pending.flushTable();
			pending.flushQuote();

			if(RULE.matcher(stripped).matches()){
				pending.flush();
				pending.blocks.add(ReportSection.HorizontalRule.INSTANCE);
				continue;
			}
			final Matcher heading = HEADING.matcher(stripped);
			if(heading.matches()){
				pending.flush();
				pending.blocks.add(new ReportSection.Heading(Math.min(MAX_HEADING_LEVEL, headingBase + heading.group(1).length()), heading.group(2)));
				continue;
			}
			//a line underlined with === or --- is a heading (and not a rule, as it has a text above it)
			if(pending.paragraph.isEmpty() && pending.items.isEmpty() && i + 1 < lines.length && itemOf(stripped) == null){
				final String underline = lines[i + 1].strip();
				final int level = (!underline.isEmpty() && StringUtils.containsOnly(underline, '=')? 1:
					(underline.length() >= 2 && StringUtils.containsOnly(underline, '-')? 2: 0));
				if(level > 0){
					pending.blocks.add(new ReportSection.Heading(Math.min(MAX_HEADING_LEVEL, headingBase + level), stripped));
					i ++;
					continue;
				}
			}
			final Matcher item = itemOf(stripped);
			if(item != null){
				pending.flushParagraph();
				final boolean ordered = (item.pattern() == ORDERED);
				int level = pending.levelOf(indentationOf(line), ordered);
				if(level == 0 && !pending.items.isEmpty() && pending.ordered != ordered){
					//(another kind of list at the first level: another list)
					pending.flushItems();
					level = pending.levelOf(indentationOf(line), ordered);
				}
				if(pending.items.isEmpty()){
					pending.ordered = ordered;
					pending.start = (ordered? Integer.parseInt(item.group(1)): 1);
				}
				pending.items.add(pending.prefixOf(level) + item.group(ordered? 2: 1));
				pending.paragraphInItem = false;
				continue;
			}
			if(!pending.items.isEmpty() && Character.isWhitespace(line.charAt(0))){
				//the continuation of an item (a paragraph of its own if a blank line was before it)
				final String separator = (pending.paragraphInItem? String.valueOf(ReportMarkup.LINE_BREAK).repeat(2): StringUtils.SPACE);
				pending.items.set(pending.items.size() - 1, pending.items.getLast() + separator + stripped);
				pending.paragraphInItem = false;
				continue;
			}
			//a definition: the term is the paragraph, in bold, and the definition is a paragraph of its own
			if(stripped.startsWith(": ") && !pending.paragraph.isEmpty() && pending.paragraph.size() <= 2 && pending.items.isEmpty()){
				final String term = String.join(StringUtils.EMPTY, pending.paragraph).strip();
				pending.paragraph.clear();
				pending.blocks.add(new ReportSection.Paragraph("**" + term + "**"));
				pending.blocks.add(quote(stripped));
				continue;
			}
			if(stripped.startsWith(": ") && !pending.blocks.isEmpty() && pending.blocks.getLast() instanceof ReportSection.Quote
					&& pending.paragraph.isEmpty()){
				//(another definition of the same term)
				pending.blocks.add(quote(stripped));
				continue;
			}

			pending.flushItems();
			pending.addToParagraph(line);
		}
		pending.flush();
		return pending.blocks;
	}

	/** @return	The number of the spaces a line begins with (a tab is four). */
	private static int indentationOf(final String line){
		int indent = 0;
		for(int i = 0; i < line.length() && (line.charAt(i) == ' ' || line.charAt(i) == '\t'); i ++)
			indent += (line.charAt(i) == '\t'? 4: 1);
		return indent;
	}

	/** @return	Whether the next line that is not blank, after a blank one in a list, goes on the item before it: it is indented, and it is not an item. */
	private static boolean continuesItem(final String[] lines, final int blank){
		int next = blank + 1;
		while(next < lines.length && lines[next].isBlank())
			next ++;
		if(next >= lines.length || indentationOf(lines[next]) < 2)
			return false;

		final String stripped = lines[next].strip();
		return (itemOf(stripped) == null && !stripped.startsWith(FENCE_BACKTICKS) && !stripped.startsWith(FENCE_TILDES)
			&& stripped.charAt(0) != TABLE_MARK && stripped.charAt(0) != QUOTE_MARK && !stripped.startsWith(MATH));
	}

	private static void addPreformatted(final Pending pending, final List<String> code){
		if(code.isEmpty())
			return;

		//(a paragraph is preformatted if it has a new line)
		pending.blocks.add(new ReportSection.Paragraph(String.join("\n", code) + "\n"));
	}

	private static Matcher itemOf(final String line){
		final Matcher bullet = BULLET.matcher(line);
		if(bullet.matches() && !RULE.matcher(line).matches())
			return bullet;
		final Matcher ordered = ORDERED.matcher(line);
		return (ordered.matches()? ordered: null);
	}

	private static List<String> cellsOf(final String line){
		final String inner = Strings.CS.removeEnd(line.substring(1), String.valueOf(TABLE_MARK));
		final List<String> cells = new ArrayList<>();
		for(final String cell : StringUtils.splitPreserveAllTokens(inner, TABLE_MARK))
			cells.add(cell.strip());
		return cells;
	}

	/** @return	The text without what is between {@code <!--} and {@code -->} (also on several lines). */
	private static String withoutComments(final String text){
		if(!text.contains("<!--"))
			return text;

		final StringBuilder sb = new StringBuilder(text.length());
		int start = 0;
		while(true){
			final int open = text.indexOf("<!--", start);
			final int close = (open >= 0? text.indexOf("-->", open + 4): -1);
			if(open < 0 || close < 0)
				break;

			sb.append(text, start, open);
			start = close + 3;
		}
		return sb.append(text, start, text.length()).toString();
	}

	/** The definition that follows the marker (two characters) of a {@code : } line. */
	private static ReportSection quote(final String stripped){
		return new ReportSection.Quote(stripped.substring(2).strip());
	}

	/**
	 * @return	The image of a paragraph that is only {@code ![alt](file)}, if the file is there and is allowed (a path of the disk, or a {@code file:}
	 * 	address; the spaces and the parentheses are encoded); {@code null} if the paragraph is something else, or the file is not.
	 */
	private static ReportSection imageOf(final String paragraph, final Predicate<Path> imageAllowed){
		final Matcher matcher = IMAGE.matcher(paragraph);
		if(!matcher.matches())
			return null;

		String address = matcher.group(2);
		if(address.startsWith("file:///"))
			address = address.substring(8);
		else if(address.startsWith("file://"))
			address = address.substring(7);
		else if(address.contains("://"))
			return null;
		try{
			final Path file = Path.of(URLDecoder.decode(address.replace("+", "%2B"), StandardCharsets.UTF_8));
			return (Files.isRegularFile(file) && imageAllowed.test(file)? new ReportSection.Image(file, matcher.group(1)): null);
		}
		catch(final IllegalArgumentException e){
			return null;
		}
	}

}
