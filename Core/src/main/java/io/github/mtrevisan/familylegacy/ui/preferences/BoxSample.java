/**
 * Copyright (c) 2020-2022 Mauro Trevisan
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
package io.github.mtrevisan.familylegacy.ui.preferences;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.individual.IndividualSummary;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.GroupReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NameReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.ui.components.projections.group.GroupData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;


/**
 * The people and the group that the preview of the dialog of the boxes draws. They are made up, not taken from the open file, so that
 * every choice of the dialog has something to show: a man and a woman with the dates of birth and of death (and so the age), two
 * occupations, an identifier, and a group with its type.
 */
final class BoxSample{

	private final FLEFModel model = new FLEFModel();
	private final Map<String, List<FLEFRecord>> events = new HashMap<>();
	private int sequence;


	BoxSample(){
		individual("I1", "Mario", "Rossi", IndividualReader.ENUM_SEX_MALE, "1850-03-01", "1920-05-02", "text.box.sample.occupation1",
			"text.box.sample.occupation2");
		individual("I2", "Anna", "Bianchi", IndividualReader.ENUM_SEX_FEMALE, "1855-06-10", "1931-01-20", "text.box.sample.occupation3", null);
		model.addRecord(FLEFRecord.createMainRecord("G1", GroupReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(GroupReader.TAG_NAME)
				.addChild(FLEFRecord.createChildWithTagAndValue("value", I18N.t("text.box.sample.group"))))
			.addChild(FLEFRecord.createChildWithTagAndValue(GroupReader.TAG_TYPE, GroupReader.ENUM_TYPE_FAMILY)));
	}


	FLEFModel model(){
		return model;
	}

	/** @return	The man (I1) or the woman (I2). */
	IndividualSummary individual(final boolean man){
		return IndividualSummary.create(model.getRecordById(man? "I1": "I2"), events, model);
	}

	GroupData group(){
		return GroupData.create(model.getRecordById("G1"), model);
	}


	private void individual(final String id, final String given, final String family, final String sex, final String birth, final String death,
			final String occupationKey1, final String occupationKey2){
		model.addRecord(FLEFRecord.createMainRecord(id, IndividualReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(IndividualReader.TAG_NAME)
				.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART)
					.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_TYPE, NameReader.ENUM_PART_TYPE_GIVEN))
					.addChild(FLEFRecord.createChildWithTagAndValue("value", given)))
				.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART)
					.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_TYPE, NameReader.ENUM_PART_TYPE_FAMILY))
					.addChild(FLEFRecord.createChildWithTagAndValue("value", family)))));
		attribute(id, IndividualAttributeReader.ENUM_TYPE_SEX, sex);
		attribute(id, IndividualAttributeReader.ENUM_TYPE_OCCUPATION, I18N.t(occupationKey1));
		if(occupationKey2 != null)
			attribute(id, IndividualAttributeReader.ENUM_TYPE_OCCUPATION, I18N.t(occupationKey2));
		event(id, EventReader.ENUM_TYPE_BIRTH, birth);
		event(id, EventReader.ENUM_TYPE_DEATH, death);
	}

	private void attribute(final String individualId, final String type, final String value){
		sequence ++;
		model.addRecord(FLEFRecord.createMainRecord("A" + sequence, IndividualAttributeReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(IndividualReader.TYPE.toLowerCase(Locale.ROOT), individualId))
			.addChild(FLEFRecord.createChildWithTagAndValue(IndividualAttributeReader.TAG_TYPE, type))
			.addChild(FLEFRecord.createChildWithTagAndValue(IndividualAttributeReader.TAG_VALUE, value)));
	}

	private void event(final String individualId, final String type, final String date){
		sequence ++;
		final FLEFRecord event = FLEFRecord.createMainRecord("E" + sequence, EventReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(EventReader.TAG_TYPE, type))
			.addChild(FLEFRecord.createChildWithTag("date")
				.addChild(FLEFRecord.createChildWithTag("value")
					.addChild(FLEFRecord.createChildWithTag("point")
						.addChild(FLEFRecord.createChildWithTag("value")
							.addChild(FLEFRecord.createChildWithTagAndValue("full_date", date)))
						.addChild(FLEFRecord.createChildWithTagAndValue("calendar", "gregorian")))));
		model.addRecord(event);
		model.addRecord(FLEFRecord.createMainRecord("EP" + sequence, EventParticipationReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(EventParticipationReader.TAG_PARTICIPANT)
				.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_PARTICIPANT_INDIVIDUAL, individualId)))
			.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_EVENT, event.getId()))
			.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_ROLE, EventParticipationReader.ENUM_ROLE_PRINCIPAL)));
		events.computeIfAbsent(individualId, k -> new ArrayList<>())
			.add(event);
	}

}
