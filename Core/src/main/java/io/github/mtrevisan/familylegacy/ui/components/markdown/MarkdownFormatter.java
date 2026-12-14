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

import org.apache.commons.lang3.StringUtils;


/**
 * The formatting commands of the Markdown editor, as pure functions of the text and of the selection: each returns an {@link Edit} (one
 * replacement of a part of the text, and the selection afterwards), or {@code null} when there is nothing to do. They know nothing about
 * Swing, so they are tested without a window; the editor applies the edit to the document in one change (so one undo takes it back).
 * <p>
 * Every command that is the same twice is a toggle: bold on a bold text takes the bold away, a heading of the level it already has
 * becomes a plain line, and so on.
 */
public final class MarkdownFormatter{

	private static final String BULLET = "- ";
	private static final String TASK = "- [ ] ";
	private static final String QUOTE = "> ";
	private static final String URL_PLACEHOLDER = "url";
	private static final String TEXT_PLACEHOLDER = "text";
	private static final String HEADER_PLACEHOLDER = "Header";
	private static final String INDENT = "  ";
	private static final int MAX_HEADING_LEVEL = 6;


	/** The kinds of line that start with a marker. */
	public enum LineKind{
		//(the task is before the bullet: a task item is also a bullet one, and is told first)
		TASK, BULLET, NUMBERED, QUOTE
	}


	/**
	 * One change of the text.
	 *
	 * @param from	Where the replaced part starts.
	 * @param to	Where the replaced part ends.
	 * @param replacement	What takes the place of the part.
	 * @param selectionStart	The start of the selection after the change (in the new text).
	 * @param selectionEnd	The end of the selection after the change (in the new text).
	 */
	public record Edit(int from, int to, String replacement, int selectionStart, int selectionEnd){

		/** @return	The text after the change. */
		public String applyTo(final String text){
			return text.substring(0, from) + replacement + text.substring(to);
		}

	}


	private MarkdownFormatter(){}


	/**
	 * Surrounds the selection with a marker (or takes it away if it is already there); with no selection the markers are written and the
	 * caret is put between them.
	 *
	 * @param text	The text.
	 * @param start	The start of the selection.
	 * @param end	The end of the selection.
	 * @param marker	The marker ({@code **} for bold, {@code *} for italic, ...).
	 */
	public static Edit toggleWrap(final String text, final int start, final int end, final String marker){
		final int length = marker.length();
		if(start == end){
			final int caret = start + length;
			return new Edit(start, end, marker + marker, caret, caret);
		}

		final String selected = text.substring(start, end);
		//the marker is inside the selection (a single character marker that is the first of a longer one, as in **bold**, does not count)
		if(selected.length() >= 2 * length && selected.startsWith(marker) && selected.endsWith(marker)
				&& !(length == 1 && (selected.charAt(1) == marker.charAt(0) || selected.charAt(selected.length() - 2) == marker.charAt(0)))){
			final String inner = selected.substring(length, selected.length() - length);
			return new Edit(start, end, inner, start, start + inner.length());
		}
		//the marker is right outside the selection
		if(start >= length && text.startsWith(marker, start - length) && text.startsWith(marker, end)
				&& !(length == 1 && (start >= 2 && text.charAt(start - 2) == marker.charAt(0) || end + 1 < text.length() && text.charAt(end + 1) == marker.charAt(0))))
			return new Edit(start - length, end + length, selected, start - length, end - length);

		return new Edit(start, end, marker + selected + marker, start + length, end + length);
	}

	/** Code: a text of a line between backticks, a text of more lines in a fenced block. */
	public static Edit toggleCode(final String text, final int start, final int end){
		if(start == end || text.substring(start, end).indexOf('\n') < 0)
			return toggleWrap(text, start, end, "`");

		//whole lines: a fence is on a line of its own (in the middle of a line it would be inline code)
		final int last = lastPosition(text, start, end);
		final int from = lineStart(text, start);
		final int to = lineEnd(text, last);
		final String block = text.substring(from, to);
		final String[] lines = StringUtils.splitPreserveAllTokens(block, '\n');
		//already a fenced block: the fences are taken away
		if(lines.length >= 2 && lines[0].strip().startsWith("```") && lines[lines.length - 1].strip().equals("```")){
			final String inner = StringUtils.join(lines, '\n', 1, lines.length - 1);
			return new Edit(from, to, inner, from, from + inner.length());
		}

		final String fenced = "```\n" + block + "\n```";
		return new Edit(from, to, fenced, from + 4, from + 4 + block.length());
	}

	/**
	 * A link: {@code [selection](url)} with {@code url} selected, or, if the selection is an address, {@code [text](address)} with {@code text}
	 * selected; with nothing selected, {@code [text](url)} with {@code text} selected (it is what is written first).
	 */
	public static Edit link(final String text, final int start, final int end){
		final String selected = text.substring(start, end);
		if(selected.startsWith("http://") || selected.startsWith("https://")){
			final String link = "[" + TEXT_PLACEHOLDER + "](" + selected + ")";
			return new Edit(start, end, link, start + 1, start + 1 + TEXT_PLACEHOLDER.length());
		}

		final String label = (selected.isEmpty()? TEXT_PLACEHOLDER: selected);
		final String link = "[" + label + "](" + URL_PLACEHOLDER + ")";
		//with nothing selected the text of the link is what is written first
		if(selected.isEmpty())
			return new Edit(start, end, link, start + 1, start + 1 + label.length());
		final int urlStart = start + label.length() + 3;
		return new Edit(start, end, link, urlStart, urlStart + URL_PLACEHOLDER.length());
	}

	/**
	 * A footnote: the reference ({@code [^n]}) after the selection (or at the caret), and its note ({@code [^n]: }) at the end of the text,
	 * under a blank line (right under the notes there already are), with the caret after it, to write the note. The number is the next free one.
	 */
	public static Edit footnote(final String text, final int start, final int end){
		final String label = String.valueOf(nextFootnote(text));
		final String reference = "[^" + label + "]";
		final String before = text.substring(0, end);
		final String after = StringUtils.stripEnd(text.substring(end), "\r\n");
		final String whole = before + after;
		final String lastLine = whole.substring(whole.lastIndexOf('\n') + 1);
		//(the notes are one under the other, and the first is set apart from the text)
		final String separation = (lastLine.startsWith("[^") && lastLine.contains("]:")? "\n": "\n\n");
		final String replacement = reference + after + separation + reference + ": ";
		final int caret = end + replacement.length();
		return new Edit(end, text.length(), replacement, caret, caret);
	}

	/** @return	the number after the highest of the numbers of the footnotes of the text ({@code [^3]}), 1 if it has none. */
	private static int nextFootnote(final String text){
		int highest = 0;
		int from = text.indexOf("[^");
		while(from >= 0){
			final int close = text.indexOf(']', from + 2);
			if(close > from + 2 && close - from - 2 <= 6 && StringUtils.isNumeric(text.substring(from + 2, close)))
				highest = Math.max(highest, Integer.parseInt(text.substring(from + 2, close)));
			from = text.indexOf("[^", from + 2);
		}
		return highest + 1;
	}

	/**
	 * The citation of a source: a link to its record ({@code [text](flef:id)}, as the link to any record), the selected text being the text of the
	 * link (or {@code label}, the title of the source, if nothing is selected); the caret goes after it, to go on writing. The reports list the
	 * sources that the notes link to in a bibliography.
	 */
	public static Edit citation(final String text, final int start, final int end, final String id, final String label){
		final String selected = text.substring(start, end);
		final String citation = "[" + escapeBrackets(selected.isEmpty()? label: selected) + "](flef:" + id + ")";
		final int caret = start + citation.length();
		return new Edit(start, end, citation, caret, caret);
	}

	/**
	 * An image: {@code ![alt](address)}, the selected text being the alternative text (or {@code defaultAlt}, selected to be written over, if
	 * nothing is selected; with a selection the caret goes after the image).
	 */
	public static Edit image(final String text, final int start, final int end, final String defaultAlt, final String address){
		final String selected = text.substring(start, end);
		final String alt = escapeBrackets(selected.isEmpty()? defaultAlt: selected);
		final String image = "![" + alt + "](" + address + ")";
		if(selected.isEmpty())
			return new Edit(start, end, image, start + 2, start + 2 + alt.length());

		final int caret = start + image.length();
		return new Edit(start, end, image, caret, caret);
	}

	/**
	 * @param path	The path of a file of the disk.
	 * @return	The path as the address of a Markdown image: with forward slashes, and the spaces and the parentheses (that would end the address)
	 * 	encoded.
	 */
	public static String imageAddress(final String path){
		return StringUtils.replaceEach(path.replace('\\', '/'), new String[]{"%", " ", "(", ")", "#", "?"},
			new String[]{"%25", "%20", "%28", "%29", "%23", "%3F"});
	}

	/** @return	the text with the square brackets escaped, so that they do not close the text of a link or of an image. */
	private static String escapeBrackets(final String label){
		return StringUtils.replaceEach(label, new String[]{"[", "]"}, new String[]{"\\[", "\\]"});
	}

	/** @return	the end of the selection, a selection that ends at the beginning of a line not including that line. */
	private static int lastPosition(final String text, final int start, final int end){
		return (end > start && text.charAt(end - 1) == '\n'? end - 1: end);
	}

	/**
	 * The start of a link to a record: {@code [selection](flef:} with the caret after the colon (the editor then offers to choose the
	 * record).
	 */
	public static Edit recordLink(final String text, final int start, final int end, final String prefix){
		final String selected = text.substring(start, end);
		final String label = (selected.isEmpty()? TEXT_PLACEHOLDER: selected);
		final String opening = "[" + label + "](" + prefix;
		return new Edit(start, end, opening, start + opening.length(), start + opening.length());
	}

	/**
	 * A horizontal rule ({@code ---}) after the line of the end of the selection, set apart by blank lines (a dash line right under a text would
	 * make a heading of it), with the caret on the line after it, to go on writing. The text of the selection is not touched.
	 */
	public static Edit rule(final String text, final int start, final int end){
		final int last = lastPosition(text, start, end);
		final int lineEnd = lineEnd(text, last);
		final String replacement = separationBefore(text, last) + "---\n";
		final int caret = lineEnd + replacement.length();
		return new Edit(lineEnd, lineEnd, replacement, caret, caret);
	}

	/**
	 * A table of {@code rows} lines (the headers, then the lines of the body) and {@code columns} columns, after the line of the end of the
	 * selection, set apart by blank lines, with the first header selected (to be written over). The text of the selection is not touched.
	 *
	 * @param rows	The number of lines, headers included (at least 1: the headers alone).
	 * @param columns	The number of columns (at least 1).
	 */
	public static Edit table(final String text, final int start, final int end, final int rows, final int columns){
		final int last = lastPosition(text, start, end);
		final int lineEnd = lineEnd(text, last);
		final String separation = separationBefore(text, last);
		final StringBuilder block = new StringBuilder("|");
		for(int column = 1; column <= columns; column ++)
			block.append(' ').append(HEADER_PLACEHOLDER).append(' ').append(column).append(" |");
		block.append('\n').append('|').append(StringUtils.repeat(" --- |", columns));
		for(int row = 1; row < rows; row ++)
			block.append('\n').append('|').append(StringUtils.repeat("   |", columns));
		final String replacement = separation + block + "\n";
		//(the first header: after the bar and the space)
		final int headerStart = lineEnd + separation.length() + 2;
		return new Edit(lineEnd, lineEnd, replacement, headerStart, headerStart + HEADER_PLACEHOLDER.length() + 2);
	}

	/**
	 * @return	what separates a block written after the line of {@code position} from it: a block needs a blank line before it (a line of dashes
	 * 	right under a text would make a heading of it), that is the line itself if it is blank and the one before it is a text, or a new one if the
	 * 	line is a text.
	 */
	private static String separationBefore(final String text, final int position){
		final int lineStart = lineStart(text, position);
		final boolean blank = text.substring(lineStart, lineEnd(text, position)).isBlank();
		final boolean afterText = (lineStart > 0 && !text.substring(lineStart(text, lineStart - 1), lineStart - 1).isBlank());
		return (blank? (afterText? "\n": StringUtils.EMPTY): "\n\n");
	}

	/**
	 * A heading on every line of the selection: the lines of another level (or none) get this one, the lines that already have it become plain.
	 *
	 * @param level	The level, from 1 to 6.
	 */
	public static Edit toggleHeading(final String text, final int start, final int end, final int level){
		final Region region = region(text, start, end);
		final String[] lines = region.lines();
		final String hashes = StringUtils.repeat('#', Math.min(level, MAX_HEADING_LEVEL));
		boolean all = true;
		for(final String line : lines)
			if(!line.isBlank() || lines.length == 1)
				all &= (headingLevel(line) == level);

		for(int i = 0; i < lines.length; i ++){
			if(lines[i].isBlank() && lines.length > 1)
				continue;

			final String plain = lines[i].substring(headingPrefixLength(lines[i]));
			lines[i] = (all? plain: hashes + " " + plain);
		}
		return region.replace(lines, start, end);
	}

	/**
	 * Makes the lines of the selection a list (or a quote), or plain lines if they all are that already.
	 */
	public static Edit toggleLines(final String text, final int start, final int end, final LineKind kind){
		final Region region = region(text, start, end);
		final String[] lines = region.lines();
		final boolean single = (lines.length == 1);
		boolean all = true;
		for(final String line : lines)
			if(!line.isBlank() || single)
				all &= (kindOf(line.substring(indentation(line))) == kind);

		int number = 1;
		for(int i = 0; i < lines.length; i ++){
			if(lines[i].isBlank() && !single)
				continue;

			final int indent = indentation(lines[i]);
			final String rest = lines[i].substring(indent);
			final String content = stripAnyMarker(rest);
			if(all)
				lines[i] = lines[i].substring(0, indent) + content;
			else{
				lines[i] = lines[i].substring(0, indent) + marker(kind, number) + content;
				number ++;
			}
		}
		return region.replace(lines, start, end);
	}

	/**
	 * What Enter does on a line of a list: a new item (a numbered one with the next number, one that is indented like the line), or, on an item
	 * that is empty, the end of the list (the marker goes away and the line is left blank).
	 *
	 * @param text	The text.
	 * @param caret	The caret (there is no selection).
	 * @return	The edit, or {@code null} if the line is not an item of a list (Enter acts as it always does).
	 */
	public static Edit continueList(final String text, final int caret){
		final int lineStart = lineStart(text, caret);
		final String beforeCaret = text.substring(lineStart, caret);
		final int indent = indentation(beforeCaret);
		final String rest = beforeCaret.substring(indent);
		final LineKind kind = kindOf(rest);
		if(kind == null)
			return null;

		final int length = markerLength(rest, kind);
		//(the caret has to be after the marker)
		if(rest.length() < length)
			return null;

		final String content = rest.substring(length);
		if(content.isBlank() && caret == lineEnd(text, caret)){
			//an empty item: the list ends
			return new Edit(lineStart, caret, StringUtils.EMPTY, lineStart, lineStart);
		}

		final String next = beforeCaret.substring(0, indent) + marker(kind, (kind == LineKind.NUMBERED? numberOf(rest) + 1: 1));
		final String insertion = "\n" + next;
		final int position = caret + insertion.length();
		return new Edit(caret, caret, insertion, position, position);
	}

	/**
	 * The effect of Tab (indent) or Shift+Tab (outdent) on the lines of a list.
	 *
	 * @param indent	{@code true} to indent, {@code false} to outdent.
	 * @return	The edit, or {@code null} if the caret is not in a list line (Tab acts as it always does), or the line cannot be outdented more.
	 */
	public static Edit shiftList(final String text, final int start, final int end, final boolean indent){
		final Region region = region(text, start, end);
		final String[] lines = region.lines();
		boolean list = false;
		for(final String line : lines)
			list |= (kindOf(line.substring(indentation(line))) != null);
		if(!list)
			return null;

		boolean changed = false;
		for(int i = 0; i < lines.length; i ++){
			if(kindOf(lines[i].substring(indentation(lines[i]))) == null)
				continue;

			if(indent){
				lines[i] = INDENT + lines[i];
				changed = true;
			}
			else{
				final int spaces = Math.min(INDENT.length(), indentation(lines[i]));
				if(spaces > 0){
					lines[i] = lines[i].substring(spaces);
					changed = true;
				}
			}
		}
		return (changed? region.replace(lines, start, end): null);
	}


	/** The whole lines a selection touches. */
	private record Region(int from, int to, String[] lines){

		/**
		 * The edit that puts the new lines in place of the old ones. A selection stays selected (the whole lines); a caret stays where it was
		 * in the line (after what was written before it), so that the user goes on writing.
		 */
		Edit replace(final String[] newLines, final int start, final int end){
			final String replacement = String.join("\n", newLines);
			if(start == end){
				final int caret = Math.clamp(start + replacement.length() - (to - from), from, from + replacement.length());
				return new Edit(from, to, replacement, caret, caret);
			}
			return new Edit(from, to, replacement, from, from + replacement.length());
		}

	}

	private static Region region(final String text, final int start, final int end){
		//a selection that ends at the beginning of a line does not include that line
		final int last = (end > start && text.charAt(end - 1) == '\n'? end - 1: end);
		final int from = lineStart(text, start);
		final int to = lineEnd(text, last);
		final String block = text.substring(from, to);
		//(an empty line is a line: the split of an empty text gives no line)
		return new Region(from, to, (block.isEmpty()? new String[]{StringUtils.EMPTY}: StringUtils.splitPreserveAllTokens(block, '\n')));
	}

	private static int lineStart(final String text, final int position){
		return text.lastIndexOf('\n', position - 1) + 1;
	}

	private static int lineEnd(final String text, final int position){
		final int index = text.indexOf('\n', position);
		return (index < 0? text.length(): index);
	}

	private static int indentation(final String line){
		int count = 0;
		while(count < line.length() && line.charAt(count) == ' ')
			count ++;
		return count;
	}

	private static int headingPrefixLength(final String line){
		final int level = headingLevel(line);
		return (level > 0? level + 1: 0);
	}

	private static int headingLevel(final String line){
		int count = 0;
		while(count < line.length() && line.charAt(count) == '#')
			count ++;
		return (count > 0 && count <= MAX_HEADING_LEVEL && count < line.length() && line.charAt(count) == ' '? count: 0);
	}

	private static String marker(final LineKind kind, final int number){
		return switch(kind){
			case TASK -> TASK;
			case BULLET -> BULLET;
			case QUOTE -> QUOTE;
			case NUMBERED -> number + ". ";
		};
	}

	/** @return	the kind of the marker a line (without its indentation) starts with, or {@code null}. */
	private static LineKind kindOf(final String rest){
		for(final LineKind kind : LineKind.values())
			if(markerLength(rest, kind) > 0)
				return kind;
		return null;
	}

	/** @return	the length of the marker of a kind at the start of a line (without its indentation), 0 if it has none. */
	private static int markerLength(final String rest, final LineKind kind){
		switch(kind){
			case TASK -> {
				//a bullet marker, then [ ] or [x], then a space
				return (rest.length() >= TASK.length() && "-*+".indexOf(rest.charAt(0)) >= 0 && rest.charAt(1) == ' ' && rest.charAt(2) == '['
					&& " xX".indexOf(rest.charAt(3)) >= 0 && rest.charAt(4) == ']' && rest.charAt(5) == ' '? TASK.length(): 0);
			}
			case BULLET -> {
				return (rest.length() >= 2 && "-*+".indexOf(rest.charAt(0)) >= 0 && rest.charAt(1) == ' '? 2: 0);
			}
			case QUOTE -> {
				return (rest.startsWith(QUOTE)? QUOTE.length(): 0);
			}
			default -> {
				int digits = 0;
				while(digits < rest.length() && Character.isDigit(rest.charAt(digits)))
					digits ++;
				return (digits > 0 && rest.startsWith(". ", digits)? digits + 2: 0);
			}
		}
	}

	private static int numberOf(final String rest){
		int digits = 0;
		while(digits < rest.length() && Character.isDigit(rest.charAt(digits)))
			digits ++;
		//(more digits than an int holds are not a number to count on: the list goes on from 1)
		return (digits > 9? 0: Integer.parseInt(rest.substring(0, digits)));
	}

	private static String stripAnyMarker(final String rest){
		final LineKind kind = kindOf(rest);
		return (kind == null? rest: rest.substring(markerLength(rest, kind)));
	}

}
