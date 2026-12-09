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
package io.github.mtrevisan.familylegacy.quickentry;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import org.apache.commons.lang3.StringUtils;

import java.util.List;
import java.util.Locale;


/**
 * How a person of a household is related to its head, as a census says it (<em>head</em>, <em>wife</em>, <em>son</em>, <em>servant</em>...).
 * Only the kinds that a relationship can say are told apart; anything else (a servant, a boarder, a nephew) is {@link #OTHER}: the person
 * takes part in the record, and the words of the document are kept in a note.
 * <p>
 * The words of each kind are the translated texts {@code record_form.relation.<kind>} (the label) and
 * {@code record_form.relation.<kind>.synonyms} (other words, separated by commas); the comparison ignores case and accents.
 */
public enum HouseholdRelation{

	/** The person the household is named after. */
	HEAD(null, false),
	/** The wife, the husband or the partner of the head. */
	SPOUSE(RelationshipReader.ENUM_TYPE_SPOUSE, true),
	/** A son or a daughter of the head. */
	CHILD(RelationshipReader.ENUM_TYPE_CHILD, false),
	/** The father or the mother of the head. */
	PARENT(RelationshipReader.ENUM_TYPE_CHILD, true),
	/** Anybody else: a relative that a relationship cannot say, a servant, a boarder. */
	OTHER(null, false);


	private final String relationshipType;
	private final boolean headIsSubject;


	HouseholdRelation(final String relationshipType, final boolean headIsSubject){
		this.relationshipType = relationshipType;
		this.headIsSubject = headIsSubject;
	}


	/** @return	The kinds that the form offers (all but {@link #OTHER}, which is whatever else the user types). */
	public static List<HouseholdRelation> offered(){
		return List.of(HEAD, SPOUSE, CHILD, PARENT);
	}

	/**
	 * @param text	What the document says (a label or a synonym, in any case; blank: nothing is said).
	 * @return	The kind of the text, {@link #OTHER} if no kind has it, {@code null} if the text is blank.
	 */
	public static HouseholdRelation of(final String text){
		final String key = NameLookup.fold(text);
		if(key.isEmpty())
			return null;

		for(final HouseholdRelation relation : offered())
			if(key.equals(NameLookup.fold(relation.label())))
				return relation;
		for(final HouseholdRelation relation : offered())
			for(final String synonym : StringUtils.split(I18N.t("record_form.relation." + relation.key() + ".synonyms", StringUtils.EMPTY), ','))
				if(key.equals(NameLookup.fold(synonym)))
					return relation;
		return OTHER;
	}


	/** @return	The text shown for the kind. */
	public String label(){
		return I18N.t("record_form.relation." + key(), key());
	}

	/** @return	The type of the relationship that links the person to the head ({@code null} if the kind says none). */
	public String relationshipType(){
		return relationshipType;
	}

	/** @return	Whether the head is the subject of the relationship and the person its target (the spouse, the parent), not the opposite. */
	public boolean headIsSubject(){
		return headIsSubject;
	}

	private String key(){
		return name().toLowerCase(Locale.ROOT);
	}

}
