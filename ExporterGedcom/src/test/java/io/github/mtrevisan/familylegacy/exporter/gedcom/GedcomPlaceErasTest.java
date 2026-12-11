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
package io.github.mtrevisan.familylegacy.exporter.gedcom;

import io.github.mtrevisan.familylegacy.exporter.ExportOptions;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;


/** A place that was part of different jurisdictions in different eras is written with the container of the year of the event. */
class GedcomPlaceErasTest{

	private static final String AUDIT = "\taudit.creation.date 2020-01-01T00:00:00Z\n";

	@TempDir
	Path directory;


	private static String place(final String id, final String name){
		return "place " + id + " {\n\tname.value " + name + "\n\ttype city\n" + AUDIT + "}\n";
	}

	private static String relation(final String id, final String subject, final String target, final String validFrom, final String validTo){
		return "place_relationship " + id + " {\n\tsubject.place " + subject + "\n\ttarget.place " + target + "\n\ttype administrative_part_of\n"
			+ (validFrom != null? "\tvalid_from.value.point.value.full_date " + validFrom + "\n": "")
			+ (validTo != null? "\tvalid_to.value.point.value.full_date " + validTo + "\n": "")
			+ AUDIT + "}\n";
	}

	private static String person(final String id, final String name){
		return "individual " + id + " {\n\tname.part.type given\n\tname.part.value " + name + "\n" + AUDIT + "}\n";
	}

	private static String birth(final String id, final String individual, final String date, final String place){
		return "event " + id + " {\n\ttype birth\n" + (date != null? "\tdate.value.point.value.full_date " + date + "\n": "")
			+ "\tplace.place " + place + "\n" + AUDIT + "}\n"
			+ "event_participation EP" + id + " {\n\tevent " + id + "\n\tparticipant.individual " + individual + "\n\trole principal\n" + AUDIT + "}\n";
	}

	private String export(final String flef, final boolean version7) throws IOException{
		final FLEFModel model = new FLEFParser().parse(flef);
		final Path target = directory.resolve("out.ged");
		(version7? new Gedcom7FileExporter(): new Gedcom551FileExporter()).export(model, target, ExportOptions.everything(), (percent, text) -> {});
		return Files.readString(target, StandardCharsets.UTF_8);
	}


	@Test
	void theContainerOfTheYearOfTheEventIsWritten() throws IOException{
		final String flef = place("P1", "Borgo") + place("P2", "Veneto") + place("P3", "Lombardy")
			+ relation("PR1", "P1", "P2", null, "1800") + relation("PR2", "P1", "P3", "1801", null)
			+ person("I1", "Mario") + person("I2", "Anna")
			+ birth("E1", "I1", "1750", "P1") + birth("E2", "I2", "1850", "P1");

		for(final boolean version7 : new boolean[]{false, true}){
			final String gedcom = export(flef, version7);

			Assertions.assertTrue(gedcom.contains("PLAC Borgo, Veneto\n") || gedcom.contains("PLAC Borgo, Veneto\r\n"), gedcom);
			Assertions.assertTrue(gedcom.contains("PLAC Borgo, Lombardy\n") || gedcom.contains("PLAC Borgo, Lombardy\r\n"), gedcom);
		}
	}

	@Test
	void anUndatedEventTakesTheContainerWithNoLimitsElseTheFirstOne() throws IOException{
		final String unlimited = place("P1", "Borgo") + place("P2", "Veneto") + place("P3", "Lombardy")
			+ relation("PR1", "P1", "P2", "1700", "1800") + relation("PR2", "P1", "P3", null, null)
			+ person("I1", "Mario") + birth("E1", "I1", null, "P1");
		final String limited = place("P1", "Borgo") + place("P2", "Veneto") + place("P3", "Lombardy")
			+ relation("PR1", "P1", "P2", "1700", "1800") + relation("PR2", "P1", "P3", "1801", "1900")
			+ person("I1", "Mario") + birth("E1", "I1", null, "P1");

		Assertions.assertTrue(export(unlimited, false).contains("PLAC Borgo, Lombardy"));
		Assertions.assertTrue(export(limited, false).contains("PLAC Borgo, Veneto"));
	}

	@Test
	void aSingleContainerIsWrittenWhateverTheYear() throws IOException{
		final String flef = place("P1", "Borgo") + place("P2", "Veneto") + relation("PR1", "P1", "P2", "1700", "1800")
			+ person("I1", "Mario") + birth("E1", "I1", "1950", "P1");

		Assertions.assertTrue(export(flef, false).contains("PLAC Borgo, Veneto"));
	}

}
