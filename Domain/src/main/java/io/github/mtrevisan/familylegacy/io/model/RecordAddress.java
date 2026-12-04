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
package io.github.mtrevisan.familylegacy.io.model;

import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


/**
 * The one way to say "this record" outside the file: the address of a record is {@code flef:<Id>} ({@code flef:I12}), the identifier of the
 * record with the prefix that the links of the notes already use ({@code [Giovanni](flef:I12)}).
 * <p>
 * The address is what a note, a report, a bookmark or a message to somebody else carries to point at a record, and what the user can type
 * to go to it: this class writes it, reads it back (from the bare address, from the identifier alone and from a whole Markdown link) and
 * finds the addresses written in a text.
 * <p>
 * {@code flef:confidential} is not an address: it marks the confidential text of a note.
 */
public final class RecordAddress{

	/** What starts an address. */
	public static final String PREFIX = FLEFModel.FLEF_LINK_PREFIX;
	/** The word after the prefix that marks confidential text: it is not a record. */
	public static final String CONFIDENTIAL = "confidential";

	private static final String ID = "[A-Za-z][A-Za-z0-9_-]*";
	private static final Pattern BARE_ID = Pattern.compile(ID);
	/** A link to a record inside a text; the identifier ends where the characters of an identifier end ({@code flef:I12.} is {@code I12}). */
	private static final Pattern LINK = Pattern.compile(Pattern.quote(PREFIX) + "(" + ID + ")");


	private RecordAddress(){}


	/**
	 * @param recordId	The identifier of a record.
	 * @return	Its address, {@code flef:<Id>}.
	 */
	public static String of(final String recordId){
		if(recordId == null || !BARE_ID.matcher(recordId).matches())
			throw new IllegalArgumentException("Not an identifier of a record: " + recordId);

		return PREFIX + recordId;
	}

	/**
	 * Reads what the user typed or pasted: an address ({@code flef:I12}), an identifier ({@code I12}), or a Markdown link to a record
	 * ({@code [Giovanni](flef:I12)}).
	 *
	 * @param text	The text.
	 * @return	The identifier of the record, {@code null} if the text is not an address ({@code flef:confidential} is not).
	 */
	public static String parse(final String text){
		final String stripped = StringUtils.strip(text);
		if(StringUtils.isEmpty(stripped))
			return null;

		//a whole link: the address is what is inside the parentheses
		final int open = stripped.indexOf("](");
		final String candidate = (open >= 0 && stripped.endsWith(")")
			? StringUtils.strip(stripped.substring(open + 2, stripped.length() - 1))
			: stripped);

		final String id = (Strings.CI.startsWith(candidate, PREFIX)
			? StringUtils.strip(candidate.substring(PREFIX.length()))
			: candidate);
		return (BARE_ID.matcher(id).matches() && !CONFIDENTIAL.equalsIgnoreCase(id)? id: null);
	}

	/**
	 * @param model	The model.
	 * @param text	What the user typed or pasted (see {@link #parse(String)}).
	 * @return	The record the text addresses, {@code null} if the text is not an address or the file has no such record.
	 */
	public static FLEFRecord resolve(final FLEFModel model, final String text){
		final String id = parse(text);
		if(model == null || id == null)
			return null;

		final FLEFRecord record = model.getRecordById(id);
		if(record != null)
			return record;

		//the identifiers are written in upper case, but who types them may not
		return model.getRecordById(StringUtils.upperCase(id));
	}

	/**
	 * @param text	A text, possibly with links to records.
	 * @return	The identifiers of the records it links to, each once, in the order they are written ({@code flef:confidential} is not one).
	 */
	public static List<String> links(final String text){
		if(text == null || !text.contains(PREFIX))
			return List.of();

		final Set<String> ids = new LinkedHashSet<>();
		final Matcher matcher = LINK.matcher(text);
		while(matcher.find())
			if(!CONFIDENTIAL.equalsIgnoreCase(matcher.group(1)))
				ids.add(matcher.group(1));
		return new ArrayList<>(ids);
	}

}
