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
package io.github.mtrevisan.familylegacy.search;

import io.github.mtrevisan.familylegacy.golden.GoldenProject;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NameReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


/** An event, a participation and a relationship are found by every name of the individuals they are about. */
class InvolvedPeopleNamesTest{

	private static FLEFModel modelWithAnotherNameForI1(){
		final FLEFModel model = GoldenProject.model();
		model.getRecordById("I1").addChild(FLEFRecord.createChildWithTag(IndividualReader.TAG_NAME)
			.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART)
				.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_TYPE, NameReader.ENUM_PART_TYPE_GIVEN))
				.addChild(FLEFRecord.createChildWithTagAndValue("value", "Zuanne"))));
		model.invalidateDerived();
		return model;
	}


	@Test
	void anEventHasTheNamesOfItsParticipants(){
		final FLEFModel model = modelWithAnotherNameForI1();
		final InvolvedPeopleNames names = new InvolvedPeopleNames(model);

		Assertions.assertTrue(names.names(model.getRecordById("E1")).contains("Zuanne"), "the other name of the participant");
		Assertions.assertTrue(names.names(model.getRecordById("E1")).contains("Giovanni Rossi"));
		Assertions.assertTrue(IndividualReader.extractSearchableNames(model.getRecordById("I1")).contains("Zuanne"));
		Assertions.assertFalse(names.names(model.getRecordById("E3")).contains("Zuanne"), "the birth of somebody else");
	}

	@Test
	void aRelationshipHasTheNamesOfTheTwoIndividualsItLinks(){
		final FLEFModel model = modelWithAnotherNameForI1();
		final InvolvedPeopleNames names = new InvolvedPeopleNames(model);

		final boolean found = model.getRecordsByType("RELATIONSHIP").stream()
			.anyMatch(relationship -> names.names(relationship).contains("Zuanne"));
		Assertions.assertTrue(found);
		Assertions.assertTrue(InvolvedPeopleNames.appliesTo("EVENT"));
		Assertions.assertFalse(InvolvedPeopleNames.appliesTo("SOURCE"));
	}

}
