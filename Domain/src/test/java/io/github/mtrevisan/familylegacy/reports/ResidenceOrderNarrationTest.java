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
import io.github.mtrevisan.familylegacy.io.model.readers.GroupReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.privacy.LivingPrivacy;
import io.github.mtrevisan.familylegacy.privacy.PrivacyPolicy;
import io.github.mtrevisan.familylegacy.reports.i18n.ReportLanguage;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


/** The residences of a person are told by the normalized start of the period, whatever the order of the records; those with no date last. */
class ResidenceOrderNarrationTest{

	@Test
	void theResidencesAreToldByTheStartOfThePeriodAndTheUndatedLast(){
		final FLEFModel model = new FLEFModel();
		model.addRecord(FLEFRecord.createMainRecord("I1", IndividualReader.TYPE));
		place(model, "P1", "Rome");
		place(model, "P2", "Venice");
		place(model, "P3", "Milan");
		//(the model order is the opposite of the chronological one, the undated one comes in the middle)
		residence(model, "A1", "P1", "1910-01-01");
		residence(model, "A2", "P3", null);
		residence(model, "A3", "P2", "1890-01-01");

		final ReportContext ctx = ReportContext.build(model, model.getRecordById("I1"), ReportConfig.uniform(false,
			ReportLanguage.ENGLISH, PrivacyPolicy.SHOW_ALL).withLivingPrivacy(LivingPrivacy.SHOW));
		final String narrative = new IndividualNarrator(ctx.model, ctx.index, ctx.labels, rec -> "Anna", rec -> "Anna")
			.narrate(model.getRecordById("I1"));

		final int venice = narrative.indexOf("Anna lived in Venice");
		final int rome = narrative.indexOf("Anna moved to Rome");
		final int milan = narrative.indexOf("Anna moved to Milan");
		Assertions.assertTrue(venice >= 0 && rome > venice && milan > rome, narrative);
	}


	private static void place(final FLEFModel model, final String id, final String name){
		model.addRecord(FLEFRecord.createMainRecord(id, PlaceReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(GroupReader.TAG_NAME)
				.addChild(FLEFRecord.createChildWithTagAndValue("value", name))));
	}

	private static void residence(final FLEFModel model, final String id, final String placeId, final String validFrom){
		final FLEFRecord attribute = FLEFRecord.createMainRecord(id, IndividualAttributeReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(IndividualAttributeReader.TAG_INDIVIDUAL, "I1"))
			.addChild(FLEFRecord.createChildWithTagAndValue(IndividualAttributeReader.TAG_TYPE, IndividualAttributeReader.ENUM_TYPE_RESIDENCE))
			.addChild(FLEFRecord.createChildWithTag(IndividualAttributeReader.TAG_PLACE)
				.addChild(FLEFRecord.createChildWithTagAndValue(PlaceCitationReader.TAG_PLACE, placeId)));
		if(validFrom != null)
			attribute.addChild(FLEFRecord.createChildWithTag(IndividualAttributeReader.TAG_VALID_FROM)
				.addChild(FLEFRecord.createChildWithTag("value")
					.addChild(FLEFRecord.createChildWithTag("point")
						.addChild(FLEFRecord.createChildWithTag("value")
							.addChild(FLEFRecord.createChildWithTagAndValue("full_date", validFrom)))
						.addChild(FLEFRecord.createChildWithTagAndValue("calendar", "gregorian")))));
		model.addRecord(attribute);
	}

}
