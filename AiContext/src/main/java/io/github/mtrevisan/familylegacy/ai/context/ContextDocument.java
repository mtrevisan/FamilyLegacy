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
package io.github.mtrevisan.familylegacy.ai.context;

import io.github.mtrevisan.familylegacy.externalcontext.ContextResult;
import io.github.mtrevisan.familylegacy.io.model.record.RecordAddress;
import io.github.mtrevisan.familylegacy.util.MiniJson;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


/**
 * A context made of sections, written as Markdown and as JSON, kept inside a budget of tokens.
 * <p>
 * Every section has a <em>priority</em>: the sections are written in the order they were added, but when the context is over the budget
 * the sections with the highest number are left out first (whole, never half), until it fits. The section of priority 0 (what the context is
 * about) is never left out. A section longer than {@link #MAX_LINES} lines is cut there. What was left out is said in the context and
 * returned in {@link ContextResult#omitted()}: the reader must know that something is missing.
 * </p>
 */
final class ContextDocument{

	/** The longest a section may be: a list of hundreds of lines is not context. */
	static final int MAX_LINES = 60;
	/** A token is counted as four characters, which is close enough for the budget. */
	private static final int CHARACTERS_PER_TOKEN = 4;


	/** A section: a title, the lines (each one a list item), and when it is left out. */
	record Section(String title, int priority, List<String> lines){}


	private final String kind;
	private final String subject;
	private final String title;
	private final List<Section> sections = new ArrayList<>();
	private final List<String> omitted = new ArrayList<>();


	/**
	 * @param kind	{@code person}, {@code family} or {@code research}.
	 * @param subject	The address of the individual, {@code null} for the whole file.
	 * @param title	The title of the context.
	 */
	ContextDocument(final String kind, final String subject, final String title){
		this.kind = kind;
		this.subject = subject;
		this.title = title;
	}


	/** Adds a section; one with no lines is not added. */
	void add(final String sectionTitle, final int priority, final List<String> lines){
		if(lines.isEmpty())
			return;

		List<String> kept = lines;
		if(lines.size() > MAX_LINES){
			kept = new ArrayList<>(lines.subList(0, MAX_LINES));
			final int more = lines.size() - MAX_LINES;
			kept.add("… and " + more + " more, not listed");
			omitted.add(sectionTitle + ": " + more + " more lines not listed (the list is cut at " + MAX_LINES + ")");
		}
		sections.add(new Section(sectionTitle, priority, kept));
	}

	/** Says that something was left out for a reason other than the budget (the privacy, usually). */
	void omit(final String what){
		omitted.add(what);
	}

	/** @return	Whether the context has at least one section. */
	boolean isEmpty(){
		return sections.isEmpty();
	}


	/** @return	The context, within the budget. */
	ContextResult render(final int tokenBudget){
		final List<Section> shown = new ArrayList<>(sections);
		final List<String> notes = new ArrayList<>(omitted);
		while(tokens(markdown(shown, notes)) > tokenBudget){
			final Section last = leastImportant(shown);
			if(last == null){
				notes.add("Even what the context is about does not fit in the budget of " + tokenBudget + " tokens");

				break;
			}

			shown.remove(last);
			notes.add(last.title() + ": " + last.lines().size() + " lines left out to fit in the budget of " + tokenBudget + " tokens");
		}
		final String markdown = markdown(shown, notes);
		return new ContextResult(markdown, json(shown, notes, tokens(markdown)), tokens(markdown), notes, null);
	}

	/** @return	The section to leave out first: the highest priority number above 0 (the last one added if several). */
	private static Section leastImportant(final List<Section> shown){
		Section found = null;
		for(final Section section : shown)
			if(section.priority() > 0 && (found == null || section.priority() >= found.priority()))
				found = section;
		return found;
	}

	private static int tokens(final String text){
		return (text.length() + CHARACTERS_PER_TOKEN - 1) / CHARACTERS_PER_TOKEN;
	}

	private String markdown(final List<Section> shown, final List<String> notes){
		final StringBuilder out = new StringBuilder();
		out.append("# ").append(title).append('\n');
		for(final Section section : shown){
			out.append("\n## ").append(section.title()).append('\n');
			for(final String line : section.lines())
				out.append(line.startsWith("- ") || line.startsWith("… ")? "": "- ").append(line).append('\n');
		}
		if(!notes.isEmpty()){
			out.append("\n## What is not in this context\n");
			for(final String note : notes)
				out.append("- ").append(note).append('\n');
		}
		return out.toString();
	}

	private String json(final List<Section> shown, final List<String> notes, final int tokens){
		final Map<String, Object> root = new LinkedHashMap<>();
		root.put("kind", kind);
		root.put("subject", subject);
		root.put("title", title);
		root.put("estimatedTokens", tokens);
		final List<Object> list = new ArrayList<>();
		for(final Section section : shown){
			final Map<String, Object> entry = new LinkedHashMap<>();
			entry.put("title", section.title());
			entry.put("lines", section.lines());
			final List<String> addresses = new ArrayList<>();
			for(final String line : section.lines())
				for(final RecordAddress address : RecordAddress.findAll(line))
					if(!addresses.contains(address.uri()))
						addresses.add(address.uri());
			entry.put("addresses", addresses);
			list.add(entry);
		}
		root.put("sections", list);
		root.put("omitted", notes);
		return MiniJson.write(root);
	}

}
