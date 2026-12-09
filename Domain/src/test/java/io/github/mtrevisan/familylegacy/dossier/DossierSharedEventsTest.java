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
package io.github.mtrevisan.familylegacy.dossier;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NameReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


/** An event is one row in the dossier of each person who took part, that says the role of the person and the others in one line. */
class DossierSharedEventsTest{

	private static FLEFRecord person(final String id, final String given){
		return FLEFRecord.createMainRecord(id, IndividualReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(IndividualReader.TAG_NAME)
				.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART)
					.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_TYPE, NameReader.ENUM_PART_TYPE_GIVEN))
					.addChild(FLEFRecord.createChildWithTagAndValue("value", given))));
	}

	private static FLEFRecord participation(final String id, final String eventId, final String personId, final String role){
		return FLEFRecord.createMainRecord(id, EventParticipationReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(EventParticipationReader.TAG_PARTICIPANT)
				.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_PARTICIPANT_INDIVIDUAL, personId)))
			.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_EVENT, eventId))
			.addChild(FLEFRecord.createChildWithTagAndValue(EventParticipationReader.TAG_ROLE, role));
	}

	/** The baptism of Bruno (I2): Carla (I1) is the sponsor, Anna (I3) a witness. */
	private static FLEFModel baptism(){
		final FLEFModel model = new FLEFModel();
		model.addRecord(person("I1", "Carla"));
		model.addRecord(person("I2", "Bruno"));
		model.addRecord(person("I3", "Anna"));
		model.addRecord(FLEFRecord.createMainRecord("E1", EventReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(EventReader.TAG_TYPE, "baptism")));
		model.addRecord(participation("EP1", "E1", "I2", EventParticipationReader.ENUM_ROLE_PRINCIPAL));
		model.addRecord(participation("EP2", "E1", "I1", EventParticipationReader.ENUM_ROLE_SPONSOR));
		model.addRecord(participation("EP3", "E1", "I3", EventParticipationReader.ENUM_ROLE_WITNESS));
		return model;
	}

	private static String subtitleOf(final FLEFModel model, final String individualId){
		return new IndividualDossierService(model).build(individualId).entriesOf(DossierSectionType.EVENTS).getFirst().subtitle();
	}


	@Test
	void theRoleOfThePersonAndTheOthersAreInOneLine(){
		final String godparent = subtitleOf(baptism(), "I1");

		Assertions.assertTrue(godparent.startsWith("as "), godparent);
		Assertions.assertTrue(godparent.contains("with Bruno, Anna (witness)"), godparent);
		Assertions.assertFalse(godparent.contains("Carla"), "the person is not one of the others");
	}

	@Test
	void theMainParticipantHasNoRoleOnlyTheOthers(){
		final String principal = subtitleOf(baptism(), "I2");

		Assertions.assertTrue(principal.startsWith("with "), principal);
		Assertions.assertTrue(principal.contains("Carla (") && principal.contains("Anna ("), principal);
	}

}
