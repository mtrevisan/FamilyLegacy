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
package io.github.mtrevisan.familylegacy.importer.gedcom.converters;

import io.github.mtrevisan.familylegacy.importer.gedcom.GEDCOMHelper;
import io.github.mtrevisan.familylegacy.importer.gedcom.GEDCOMMapper;
import io.github.mtrevisan.familylegacy.importer.gedcom.GEDCOMNode;
import io.github.mtrevisan.familylegacy.importer.gedcom.GedcomTexts;
import io.github.mtrevisan.familylegacy.importer.gedcom.IDGenerator;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.apache.commons.lang3.StringUtils;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;


/**
 * Makes a residence of a census of an individual that has no residence at all: a census lists the people where they lived, so the
 * place of the census, at the date of the census, is a residence of the individual.
 * <p>
 * It is done only with both a place and a date; the residence has the same date, place and sources of the census, and a note that
 * links to it. Two censuses with the same date and place give one residence for the individual. Nothing else is inferred (no
 * continuity between two censuses).
 */
final class CensusResidences{

	private final FLEFModel model;
	/** The date and place of the residences already derived, for each individual. */
	private final Map<String, Set<String>> done = new HashMap<>();


	CensusResidences(final FLEFModel model){
		this.model = model;
	}


	/** @return the ids of the individuals that have a residence in the model. */
	Set<String> individualsWithResidence(){
		final Set<String> result = new HashSet<>();
		for(final FLEFRecord attribute : model.getRecordsByType(IndividualAttributeReader.TYPE))
			if(IndividualAttributeReader.ENUM_TYPE_RESIDENCE.equals(FLEFRecordHelper.getChildValue(attribute,
					IndividualAttributeReader.TAG_TYPE)))
				result.add(FLEFRecordHelper.getChildValue(attribute, IndividualAttributeReader.TAG_INDIVIDUAL));
		return result;
	}

	/**
	 * Adds to the model the residence that the census gives to the individual, if the census has a date and a place and the same
	 * residence is not already there.
	 *
	 * @param individualId	The id of the individual.
	 * @param event	The census event.
	 * @param node	The GEDCOM node of the census.
	 */
	void derive(final String individualId, final FLEFRecord event, final GEDCOMNode node){
		final String date = GEDCOMHelper.findFirstValue(node, GEDCOMMapper.TAG_DATE);
		final FLEFRecord place = FLEFRecordHelper.findChild(event, EventReader.TAG_PLACE);
		if(StringUtils.isBlank(date) || place == null
				|| !done.computeIfAbsent(individualId, k -> new HashSet<>())
					.add(date + "|" + FLEFRecordHelper.getChildValue(place, PlaceCitationReader.TAG_PLACE)))
			return;

		final FLEFRecord residence = FLEFRecord.createMainRecord(IDGenerator.nextId(IndividualAttributeReader.ID_PREFIX),
				IndividualAttributeReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(IndividualAttributeReader.TAG_INDIVIDUAL, individualId))
			.addChild(FLEFRecord.createChildWithTagAndValue(IndividualAttributeReader.TAG_TYPE,
				IndividualAttributeReader.ENUM_TYPE_RESIDENCE));
		GEDCOMRecordBuilder.attachValidity(residence, date);
		final FLEFRecord placeCopy = FLEFRecord.createEmpty();
		place.deepCopyTo(placeCopy);
		residence.addChild(placeCopy);
		for(final FLEFRecord citation : FLEFRecordHelper.findChildren(event, IndividualAttributeReader.TAG_SOURCE)){
			final FLEFRecord copy = FLEFRecord.createEmpty();
			citation.deepCopyTo(copy);
			residence.addChild(copy);
		}
		residence.addChild(NoteBuilder.createLinkNote(GedcomTexts.t("title.census"),
			GedcomTexts.tf("text.census_derived", event.getId(), GEDCOMMapper.FLEF_LINK_PREFIX), node));
		residence.addChild(AuditBuilder.build(node));
		model.addRecord(residence);
	}

}
