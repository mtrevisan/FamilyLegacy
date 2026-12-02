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

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.GroupReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.privacy.LivingPrivacy;
import io.github.mtrevisan.familylegacy.privacy.PrivacyPolicy;
import io.github.mtrevisan.familylegacy.reports.i18n.ReportLanguage;
import io.github.mtrevisan.reports.ReportSection;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.Map;


/** A relocation with several principals, individuals and groups: the narrative names the companions, the title names the group. */
class RelocationNarrationTest{

	private static final Map<String, String> NAMES = Map.of("I1", "Anna", "I2", "Carlo", "I3", "Maria");


	@Test
	void aLoneRelocationIsToldWithoutCompanions(){
		final FLEFModel model = model(false, false);

		final String narrative = narrate(model, "I1");

		Assertions.assertTrue(narrative.contains("Anna moved to"), narrative);
		Assertions.assertFalse(narrative.contains("together with"), narrative);
	}

	@Test
	void theOtherPrincipalsOfARelocationMoveWithThePerson(){
		final FLEFModel model = model(true, true);

		final String narrative = narrate(model, "I1");

		Assertions.assertTrue(narrative.contains("Anna, together with Carlo, Rossi family, moved to"), narrative);
		//(the witness is not a companion)
		Assertions.assertFalse(narrative.contains("Maria"), narrative);
	}

	@Test
	void theTitleOfTheEventOfAGroupNamesTheGroup(){
		final FLEFModel model = model(false, true);
		final ReportContext ctx = ReportContext.build(model, model.getRecordById("I3"), ReportConfig.uniform(false, ReportLanguage.ENGLISH,
			PrivacyPolicy.SHOW_ALL).withLivingPrivacy(LivingPrivacy.SHOW));

		final StringBuilder headings = new StringBuilder();
		for(final ReportSection section : ReportBuilder.build(ReportType.INDIVIDUAL, model, ctx.root, ctx.config,
				ReportProgressListener.NOOP).sections())
			if(section instanceof final ReportSection.Heading heading)
				headings.append(heading.text()).append('\n');

		Assertions.assertTrue(headings.toString().contains("Rossi family"), headings.toString());
		Assertions.assertTrue(headings.toString().contains("(witness)"), headings.toString());
	}


	private static String narrate(final FLEFModel model, final String personId){
		final ReportContext ctx = ReportContext.build(model, model.getRecordById(personId), ReportConfig.uniform(false,
			ReportLanguage.ENGLISH, PrivacyPolicy.SHOW_ALL).withLivingPrivacy(LivingPrivacy.SHOW));
		return new IndividualNarrator(ctx.model, ctx.index, ctx.labels, rec -> NAMES.getOrDefault(rec.getId(), rec.getId()),
			rec -> NAMES.getOrDefault(rec.getId(), rec.getId()))
			.narrate(model.getRecordById(personId));
	}

	private static FLEFModel model(final boolean withIndividual, final boolean withGroup){
		final FLEFModel model = new FLEFModel();
		for(final String id : NAMES.keySet())
			model.addRecord(FLEFRecord.createMainRecord(id, IndividualReader.TYPE));
		model.addRecord(FLEFRecord.createMainRecord("G1", GroupReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(GroupReader.TAG_NAME)
				.addChild(FLEFRecord.createChildWithTagAndValue("value", "Rossi family"))));
		model.addRecord(FLEFRecord.createMainRecord("P1", PlaceReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(GroupReader.TAG_NAME)
				.addChild(FLEFRecord.createChildWithTagAndValue("value", "Treviso"))));
		model.addRecord(FLEFRecord.createMainRecord("E1", EventReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(EventReader.TAG_TYPE, EventReader.ENUM_TYPE_RELOCATION))
			.addChild(FLEFRecord.createChildWithTag(EventReader.TAG_PLACE)
				.addChild(FLEFRecord.createChildWithTagAndValue(EventReader.TAG_PLACE, "P1"))));
		participation(model, 1, EventParticipationReader.TAG_PARTICIPANT_INDIVIDUAL, "I1", EventParticipationReader.ENUM_ROLE_PRINCIPAL);
		if(withIndividual)
			participation(model, 2, EventParticipationReader.TAG_PARTICIPANT_INDIVIDUAL, "I2", EventParticipationReader.ENUM_ROLE_PRINCIPAL);
		if(withGroup)
			participation(model, 3, EventParticipationReader.TAG_PARTICIPANT_GROUP, "G1", EventParticipationReader.ENUM_ROLE_PRINCIPAL);
		participation(model, 4, EventParticipationReader.TAG_PARTICIPANT_INDIVIDUAL, "I3", EventParticipationReader.ENUM_ROLE_WITNESS);
		return model;
	}

	private static void participation(final FLEFModel model, final int number, final String kind, final String id, final String role){
		model.addRecord(FLEFRecord.createMainRecord("EP" + number, EventParticipationReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(EventParticipationReader.TAG_PARTICIPANT)
				.addChild(FLEFRecord.createChildWithTagAndValue(kind, id)))
			.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_EVENT, "E1"))
			.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_ROLE, role)));
	}

}
