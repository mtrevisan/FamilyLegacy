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
package io.github.mtrevisan.familylegacy.individual;

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;


/** The birth and the death of the summary are the preferred assertion of the protocol: no "earliest birth, latest death" guess. */
class IndividualSummaryPreferredEventTest{

	private static final String AUDIT = "\taudit.creation.date 2020-01-01T00:00:00Z\n";


	private static String event(final String id, final String type, final String year, final String confidence){
		return "event " + id + " {\n\ttype " + type + "\n"
			+ (year != null? "\tdate.value.point {\n\t\tvalue.full_date " + year + "\n\t\tcalendar gregorian\n\t}\n": "")
			+ (confidence != null? "\tconfidence " + confidence + "\n": "") + AUDIT + "}\n";
	}

	private static String conclusion(final String id, final String status, final String preferred, final String... resolves){
		final StringBuilder text = new StringBuilder("conclusion " + id + " {\n\tissue birth_date\n\tproof_status " + status + "\n");
		for(final String target : resolves)
			text.append("\tresolves.event ").append(target).append('\n');
		return text.append("\tpreferred.event ").append(preferred).append('\n').append(AUDIT).append("}\n").toString();
	}

	private static String life(final String file, final String... eventIds){
		final FLEFModel model = new FLEFParser().parse("individual I1 {\n" + AUDIT + "}\n" + file);
		final List<FLEFRecord> events = java.util.Arrays.stream(eventIds).map(model::getRecordById).toList();
		return IndividualSummary.create(model.getRecordById("I1"), Map.of("I1", events), model).getLifeText();
	}


	@Test
	void twoBirthsWithoutConclusionNorConfidenceAreUndetermined(){
		Assertions.assertEquals("? \u2012 ?", life(event("E1", "birth", "1850-01-01", null) + event("E2", "birth", "1852-01-01", null), "E1", "E2"));
	}

	@Test
	void theOnlyBirthIsThePreferredOneEvenIfUndated(){
		Assertions.assertEquals("? \u2012 1900", life(event("E1", "birth", null, null) + event("E2", "death", "1900-01-01", null), "E1", "E2"));
		Assertions.assertEquals("1850 \u2012 ?", life(event("E1", "birth", "1850-01-01", null), "E1"));
	}

	@Test
	void theStrictlyHighestConfidenceWins(){
		Assertions.assertEquals("1852 \u2012 ?", life(event("E1", "birth", "1850-01-01", "low") + event("E2", "birth", "1852-01-01", "high"), "E1", "E2"));
		//a tie is undetermined
		Assertions.assertEquals("? \u2012 ?", life(event("E1", "birth", "1850-01-01", "high") + event("E2", "birth", "1852-01-01", "high"), "E1", "E2"));
	}

	@Test
	void theConclusionWithTheStrongestProofStatusChoosesTheEvent(){
		final String events = event("E1", "birth", "1850-01-01", "high") + event("E2", "birth", "1852-01-01", "low")
			+ event("E3", "birth", "1854-01-01", null);
		Assertions.assertEquals("1852 \u2012 ?", life(events + conclusion("C1", "supported", "E2", "E1", "E2"), "E1", "E2", "E3"));
		Assertions.assertEquals("1854 \u2012 ?", life(events + conclusion("C1", "supported", "E2", "E1", "E2")
			+ conclusion("C2", "proven", "E3", "E2", "E3"), "E1", "E2", "E3"));
	}

}
