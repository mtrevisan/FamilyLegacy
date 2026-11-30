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
package io.github.mtrevisan.familylegacy.io.model.record;

import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


/**
 * The address of a record of a file: {@code flef:<Id>} (for example {@code flef:I12}).
 * <p>
 * It is the one way to name a record outside the file: in the links of a note ({@code [Giovanni](flef:I12)}), in the context packages
 * given to an AI, in the arguments and the answers of its tools, and in the "go to record" command of the application. Whatever a
 * person or a program writes, {@link #parse(String)} reads it back, and {@link #resolve(RecordLookup)} finds the record, or tells that
 * it is not there (an address is never trusted: the record may have been deleted or merged since it was written).
 * </p>
 * <p>
 * The text {@code flef:confidential}, that marks a text as confidential, is not an address.
 * </p>
 *
 * @param id	The identifier of the record.
 */
public record RecordAddress(String id){

	/** What starts an address. */
	public static final String PREFIX = "flef:";
	/** The marker of a confidential text, that looks like an address and is not one. */
	public static final String CONFIDENTIAL_MARKER = "confidential";

	/** An address in a text (the link of a note, or the bare address): the identifier ends at a closing parenthesis, a space or a quote. */
	private static final Pattern LINK = Pattern.compile("flef:([^)\\s\"'<>\\]]+)");


	public RecordAddress{
		if(StringUtils.isBlank(id) || StringUtils.containsWhitespace(id) || CONFIDENTIAL_MARKER.equalsIgnoreCase(id))
			throw new IllegalArgumentException("Not a record identifier: '" + id + "'");
	}


	/** @return	The address of the record with the given identifier. */
	public static RecordAddress of(final String id){
		return new RecordAddress(id);
	}

	/** @return	The address of the record. */
	public static RecordAddress of(final FLEFRecord record){
		return new RecordAddress(record.getId());
	}

	/**
	 * Reads an address written in any of the usual ways: {@code flef:I12}, the bare identifier {@code I12}, a link of a note
	 * ({@code [Giovanni](flef:I12)}), with spaces or angle brackets around.
	 *
	 * @param text	What was written, possibly {@code null}.
	 * @return	The address, empty if the text holds none.
	 */
	public static Optional<RecordAddress> parse(final String text){
		if(StringUtils.isBlank(text))
			return Optional.empty();

		final String trimmed = StringUtils.strip(text, " \t\r\n<>");
		final Matcher matcher = LINK.matcher(trimmed);
		if(matcher.find())
			return fromLink(withoutTrailingPunctuation(matcher.group(1)));

		//a bare identifier
		if(!StringUtils.containsAny(trimmed, '(', ')', '[', ']', ' ', '\t', '"', '\''))
			return fromLink(trimmed);
		return Optional.empty();
	}

	/**
	 * @param text	A text, possibly {@code null}.
	 * @return	The addresses found in it (links of notes and bare {@code flef:} addresses), in the order they are written, each once.
	 */
	public static List<RecordAddress> findAll(final String text){
		if(StringUtils.isBlank(text) || !text.contains(PREFIX))
			return List.of();

		final Set<String> ids = new LinkedHashSet<>();
		final Matcher matcher = LINK.matcher(text);
		while(matcher.find()){
			final String id = withoutTrailingPunctuation(matcher.group(1));
			if(!id.isEmpty() && !CONFIDENTIAL_MARKER.equalsIgnoreCase(id))
				ids.add(id);
		}
		final List<RecordAddress> addresses = new ArrayList<>(ids.size());
		for(final String id : ids)
			addresses.add(new RecordAddress(id));
		return addresses;
	}

	/** An address at the end of a sentence is followed by its punctuation: it is not part of the identifier. */
	private static String withoutTrailingPunctuation(final String id){
		int end = id.length();
		while(end > 0 && ".,;:!?".indexOf(id.charAt(end - 1)) >= 0)
			end --;
		return id.substring(0, end);
	}

	private static Optional<RecordAddress> fromLink(final String id){
		return (StringUtils.isBlank(id) || CONFIDENTIAL_MARKER.equalsIgnoreCase(id)
			? Optional.empty()
			: Optional.of(new RecordAddress(id)));
	}


	/** @return	The address as written in a link or in a tool argument: {@code flef:<Id>}. */
	public String uri(){
		return PREFIX + id;
	}

	/** @return	The link of a note to the record: {@code [text](flef:<Id>)}. */
	public String link(final String text){
		return "[" + text + "](" + uri() + ")";
	}

	/** @return	The record, {@code null} if the file has no record with this identifier (any more). */
	public FLEFRecord resolve(final RecordLookup model){
		return (model != null? model.getRecordById(id): null);
	}

	/** @return	Whether the file has a record with this identifier. */
	public boolean exists(final RecordLookup model){
		return (resolve(model) != null);
	}

	@Override
	public String toString(){
		return uri();
	}

}
