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
package io.github.mtrevisan.familylegacy.ai.privacy;

import io.github.mtrevisan.familylegacy.ai.GoldenFile;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.FLEFWriter;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NoteReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;


/** What may leave the process: the living, the restricted, the confidential, and the free text. */
class AiPrivacyGateTest{

	private static AiPrivacyGate gate(final FLEFModel model, final AiScope scope, final boolean freeText){
		return new AiPrivacyGate(model, scope, freeText, GoldenFile.TODAY);
	}

	private static FLEFRecord attributeOf(final FLEFModel model, final String individualId, final String type){
		return model.getRecordsByType(IndividualAttributeReader.TYPE).stream()
			.filter(a -> individualId.equals(FLEFRecordHelper.getChildValue(a, IndividualAttributeReader.TAG_INDIVIDUAL))
				&& type.equals(FLEFRecordHelper.getChildValue(a, IndividualAttributeReader.TAG_TYPE)))
			.findFirst()
			.orElseThrow();
	}


	@Test
	void outsideTheLivingAreMaskedAndWhatIsAboutThemIsHidden(){
		final FLEFModel model = GoldenFile.model();
		final AiPrivacyGate gate = gate(model, AiScope.EXTERNAL, false);

		//born in 1930, his daughter, and the one of whom nothing is known: all may be living
		for(final String id : List.of("I6", "I7", "I8")){
			Assertions.assertEquals(Exposure.MASKED, gate.exposure(id), id);
			Assertions.assertEquals(AiPrivacyGate.LIVING_LABEL, gate.label(id));
			Assertions.assertTrue(gate.mayName(id));
		}
		//the birth of a living person, and his sex, are about him
		Assertions.assertEquals(Exposure.HIDDEN, gate.exposure("E10"));
		Assertions.assertEquals(Exposure.HIDDEN, gate.exposure(attributeOf(model, "I6", "sex")));
		//those who are dead are not
		Assertions.assertEquals(Exposure.VISIBLE, gate.exposure("I1"));
		Assertions.assertEquals("Giovanni Rossi", gate.label("I1"));
		Assertions.assertEquals(Exposure.VISIBLE, gate.exposure("E16"));
	}

	@Test
	void onTheMachineTheLivingAreShown(){
		final AiPrivacyGate gate = gate(GoldenFile.model(), AiScope.LOCAL_ONLY, false);

		Assertions.assertEquals(Exposure.VISIBLE, gate.exposure("I6"));
		Assertions.assertEquals("Paolo Verdi", gate.label("I6"));
		Assertions.assertEquals(Exposure.VISIBLE, gate.exposure("E10"));
		//a restriction somebody declared does not matter on the machine, only outside it is a no
		Assertions.assertEquals(Exposure.VISIBLE, gate.exposure("I4"));
	}

	@Test
	void aDeclaredRestrictionIsANoOutsideAndAConfidentialRecordIsAlwaysHidden(){
		final FLEFModel model = GoldenFile.model();
		final FLEFRecord nationalId = attributeOf(model, "I1", "national_id");

		Assertions.assertEquals(Exposure.HIDDEN, gate(model, AiScope.EXTERNAL, true).exposure("I4"));
		Assertions.assertNull(gate(model, AiScope.EXTERNAL, true).label("I4"));
		Assertions.assertEquals(Exposure.HIDDEN, gate(model, AiScope.EXTERNAL, true).exposure(nationalId));
		Assertions.assertEquals(Exposure.HIDDEN, gate(model, AiScope.LOCAL_ONLY, true).exposure(nationalId));
	}

	@Test
	void aMissingRecordIsHidden(){
		final AiPrivacyGate gate = gate(GoldenFile.model(), AiScope.EXTERNAL, false);

		Assertions.assertEquals(Exposure.HIDDEN, gate.exposure("X99"));
		Assertions.assertEquals(Exposure.HIDDEN, gate.exposure((String)null));
		Assertions.assertEquals(Exposure.HIDDEN, gate.exposure((FLEFRecord)null));
		Assertions.assertNull(gate.label("X99"));
		Assertions.assertEquals(List.of("I1", "I6"), gate.mayNameAmong(List.of("I1", "X99", "I4", "I6")));
	}

	@Test
	void theFreeTextGoesOutsideOnlyIfTheUserAllowedIt(){
		final FLEFModel model = GoldenFile.model();
		final FLEFRecord antonio = model.getRecordById("I3");
		final String text = NoteReader.extractText(FLEFRecordHelper.findChild(antonio, "note"));
		Assertions.assertTrue(text.contains("Mario Neri"), text);

		Assertions.assertNull(gate(model, AiScope.EXTERNAL, false).freeText(antonio, text));
		Assertions.assertEquals(text, gate(model, AiScope.EXTERNAL, true).freeText(antonio, text));
		Assertions.assertEquals(text, gate(model, AiScope.LOCAL_ONLY, false).freeText(antonio, text));
		//the text of a record that is not visible is never given
		Assertions.assertNull(gate(model, AiScope.EXTERNAL, true).freeText(model.getRecordById("I4"), text));
		Assertions.assertNull(gate(model, AiScope.LOCAL_ONLY, true).freeText(model.getRecordById("I1"), null));
	}

	@Test
	void aLivingWitnessDoesNotHideTheDeathOfSomebodyElseAndIsMaskedInIt(){
		final FLEFModel model = new FLEFParser().parse("""
			individual I1 {
				name.part {
					type given
					value Old
				}
			}
			individual I2 {
				name.part {
					type given
					value Young
				}
			}
			event E1 {
				type death
				date.value.point.value.full_date 1900-01-01
			}
			event_participation EP1 {
				event E1
				participant.individual I1
				role principal
			}
			event_participation EP2 {
				event E1
				participant.individual I2
				role witness
			}
			""");
		final AiPrivacyGate gate = gate(model, AiScope.EXTERNAL, false);

		Assertions.assertEquals(Exposure.VISIBLE, gate.exposure("I1"));
		Assertions.assertEquals(Exposure.MASKED, gate.exposure("I2"));
		Assertions.assertEquals(Exposure.VISIBLE, gate.exposure("E1"));
	}

	@Test
	void nothingThatIsVisibleOutsideNamesALivingPerson(){
		final FLEFModel model = GoldenFile.model();
		final AiPrivacyGate gate = gate(model, AiScope.EXTERNAL, false);

		final List<String> leaks = new ArrayList<>();
		for(final FLEFRecord record : model.getRecords()){
			//the note of the third individual is free text: the gate hands it over separately
			if(gate.exposure(record) != Exposure.VISIBLE || "I3".equals(record.getId()))
				continue;

			final String text = FLEFWriter.create().writeToString(record);
			if(text.contains("Verdi") || text.contains("Neri") || text.contains("Paolo") || text.contains("Anna") || text.contains("Mario"))
				leaks.add(record.getId());
		}
		Assertions.assertEquals(List.of(), leaks);
	}

}
