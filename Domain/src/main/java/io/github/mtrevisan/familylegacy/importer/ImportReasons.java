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
package io.github.mtrevisan.familylegacy.importer;


/** The I18N keys of the reasons why an import discards information (see {@link ImportReport}). */
public final class ImportReasons{

	/** Identifiers that FLEF cannot store yet. */
	public static final String IDENTIFIER = "import.discard.identifier";
	/** Contact data attached to an address of an event or place. */
	public static final String CONTACT_DATA = "import.discard.contact_data";
	/** Place data beyond the first place of an event, place translations and external ids. */
	public static final String PLACE_DETAIL = "import.discard.place_detail";
	/** References or details attached to a note that cannot be stored. */
	public static final String NOTE_DETAIL = "import.discard.note_detail";
	/** Media data that cannot be stored. */
	public static final String MEDIA_DETAIL = "import.discard.media_detail";
	/** Name data with no FLEF field. */
	public static final String NAME_DETAIL = "import.discard.name_detail";
	/** Date information that was lost. */
	public static final String DATE_DETAIL = "import.discard.date_detail";
	/** A date whose first bound was later than the second one: the bounds were put in order, the text of the file is kept as the original text. */
	public static final String DATE_REVERSED = "import.discard.date_reversed";
	/** Source or citation data with no FLEF field. */
	public static final String SOURCE_DETAIL = "import.discard.source_detail";
	/** A role stated by a citation that contradicts the event it is in (a witness of one's own birth): an error of the file. */
	public static final String INCONSISTENT_ROLE = "import.discard.inconsistent_role";
	/** An association that says a family relationship while the other side says another kind of link (a midwife is not a parent): an error of the file. */
	public static final String INCONSISTENT_ASSOCIATION = "import.discard.inconsistent_association";
	/** The two biological parents of a child have the same sex (the data is kept): an error of the file. */
	public static final String SAME_SEX_PARENTS = "import.discard.same_sex_parents";
	/** The two parents of a child, whose link does not say whether it is biological, have the same sex (the data is kept). */
	public static final String SAME_SEX_POSSIBLE_PARENTS = "import.discard.same_sex_possible_parents";
	/** Data that the importer does not know. */
	public static final String UNMAPPED_TAG = "import.discard.unmapped_tag";
	/** Other information that could not be imported. */
	public static final String OTHER = "import.discard.other";


	private ImportReasons(){}

}
