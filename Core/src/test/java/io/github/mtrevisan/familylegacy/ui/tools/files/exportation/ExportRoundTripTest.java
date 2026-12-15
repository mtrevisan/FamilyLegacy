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
package io.github.mtrevisan.familylegacy.ui.tools.files.exportation;

import io.github.mtrevisan.familylegacy.exporter.ExportCategory;
import io.github.mtrevisan.familylegacy.exporter.ExportDate;
import io.github.mtrevisan.familylegacy.exporter.ExportOptions;
import io.github.mtrevisan.familylegacy.exporter.ExportPreparer;
import io.github.mtrevisan.familylegacy.exporter.ExportReport;
import io.github.mtrevisan.familylegacy.exporter.ExportScope;
import io.github.mtrevisan.familylegacy.exporter.ExportView;
import io.github.mtrevisan.familylegacy.exporter.FileExporter;
import io.github.mtrevisan.familylegacy.exporter.FileExporters;
import io.github.mtrevisan.familylegacy.exporter.SourceLevel;
import io.github.mtrevisan.familylegacy.importer.FileImporter;
import io.github.mtrevisan.familylegacy.importer.FileImporters;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;


/** A model written by each exporter and read back by the matching importer keeps the people, the families, the dates and the sources. */
class ExportRoundTripTest{

	private static final String GEDCOM = String.join("\n",
		"0 HEAD", "1 GEDC", "2 VERS 5.5.1", "2 FORM LINEAGE-LINKED", "1 CHAR UTF-8", "1 SUBM @U1@",
		"0 @U1@ SUBM", "1 NAME Tester",
		"0 @I1@ INDI", "1 NAME John /Smith/", "1 SEX M", "1 BIRT", "2 DATE 12 MAR 1850", "2 PLAC Treviso, Veneto, Italy",
		"2 SOUR @S1@", "3 PAGE p. 3", "1 OCCU Farmer", "1 FAMS @F1@",
		"0 @I2@ INDI", "1 NAME Mary /Rossi/", "1 SEX F", "1 FAMS @F1@",
		"0 @I3@ INDI", "1 NAME Paul /Smith/", "1 SEX M", "1 BIRT", "2 DATE BET 1875 AND 1880", "1 FAMC @F1@",
		"0 @F1@ FAM", "1 HUSB @I1@", "1 WIFE @I2@", "1 CHIL @I3@", "1 MARR", "2 DATE 1 JAN 1872",
		"0 @S1@ SOUR", "1 TITL Parish book",
		"0 TRLR", "");

	@TempDir
	Path directory;


	@Test
	void gedcom551KeepsPeopleFamiliesDatesAndSources() throws IOException{
		assertRoundTrip("gedcom551", "gedcom", "ged");
	}

	@Test
	void gedcom7KeepsPeopleFamiliesDatesAndSources() throws IOException{
		assertRoundTrip("gedcom7", "gedcom", "ged");
	}

	@Test
	void grampsKeepsPeopleFamiliesDatesAndSources() throws IOException{
		assertRoundTrip("gramps", "gramps", "gramps");
	}

	/** Everything the GEDCOM importer puts in FLEF comes back from the exporter, for the two versions of GEDCOM. */
	@Test
	void whatTheGedcomImporterMapsIsWrittenBack() throws IOException{
		final String gedcom = String.join("\n",
			"0 HEAD", "1 GEDC", "2 VERS 5.5.1", "2 FORM LINEAGE-LINKED", "1 CHAR UTF-8", "1 SUBM @U1@",
			"0 @U1@ SUBM", "1 NAME Tester",
			"0 @I1@ INDI", "1 NAME John /Smith/", "1 SEX M", "1 ALIA @I4@",
			"1 BIRT", "2 DATE 12 MAR 1850",
			"2 SOUR @S1@", "3 PAGE p. 3", "3 QUAY 3", "3 DATA", "4 DATE 5 MAY 1851", "3 EVEN BIRT",
			"1 ASSO @I2@", "2 RELA godfather", "1 OBJE", "2 FILE a.jpg", "3 FORM jpg", "2 _DATE 1 JAN 1900", "2 _CUT Y", "2 _CUTD 1 2 30 40",
			"2 _PREF Y", "1 FAMS @F1@",
			"0 @I2@ INDI", "1 NAME Mary /Rossi/", "1 SEX F", "1 FAMS @F1@",
			"0 @I4@ INDI", "1 NAME Jon /Smyth/", "1 SEX M",
			"0 @F1@ FAM", "1 HUSB @I1@", "1 WIFE @I2@", "1 MARR", "2 TYPE civil", "2 DATE 1 JAN 1872", "1 RESI", "2 PLAC Treviso, Italy",
			"0 @S1@ SOUR", "1 TITL Parish book", "1 TEXT The text of the source", "1 _TYPE church register",
			"0 TRLR", "");
		final Path file = directory.resolve("features.ged");
		Files.writeString(file, gedcom, StandardCharsets.UTF_8);
		final FLEFModel source = importFile("gedcom", file);

		for(final String exporter : new String[]{"gedcom551", "gedcom7"}){
			export(source, exporter, exporter + ".ged", ExportOptions.everything());
			final FLEFModel back = importFile("gedcom", directory.resolve(exporter + ".ged"));

			for(final String tag : new String[]{"evidence", "crop", "preferred_image", "extract", "kind", "date", "role"})
				Assertions.assertEquals(count(source, tag), count(back, tag), exporter + ": " + tag);
			for(final String type : new String[]{"GROUP_ATTRIBUTE", "IDENTITY_HYPOTHESIS", "RELATIONSHIP", "MEDIA", "SOURCE"})
				Assertions.assertEquals(source.getRecordsByType(type).size(), back.getRecordsByType(type).size(), exporter + ": " + type);
			Assertions.assertEquals(1, source.getRecordsByType("GROUP_ATTRIBUTE").size());
			Assertions.assertEquals(1, source.getRecordsByType("IDENTITY_HYPOTHESIS").size());
		}
	}

	/** The facts that have a period, a list of given names and a role of the citation survive the export of the two versions of GEDCOM. */
	@Test
	void periodsNamesAndRolesAreWrittenBack() throws IOException{
		final String gedcom = String.join("\n",
			"0 HEAD", "1 GEDC", "2 VERS 5.5.1", "2 FORM LINEAGE-LINKED", "1 CHAR UTF-8",
			"0 @I1@ INDI", "1 NAME John James /Smith/", "2 GIVN John, James", "1 SEX M",
			"1 EVEN Johnny", "2 TYPE Nickname", "2 DATE FROM 1860 TO 1870",
			"1 RESI", "2 PLAC Treviso, Italy", "2 DATE BEF 1900", "2 AGE 30y",
			"1 FAMS @F1@",
			"0 @I2@ INDI", "1 NAME Mary /Rossi/", "1 SEX F", "1 FAMS @F1@",
			"0 @F1@ FAM", "1 HUSB @I1@", "1 WIFE @I2@", "1 MARR", "2 TYPE civil", "2 DATE 1 JAN 1872",
			"0 TRLR", "");
		final Path file = directory.resolve("periods.ged");
		Files.writeString(file, gedcom, StandardCharsets.UTF_8);
		final FLEFModel source = importFile("gedcom", file);

		for(final String exporter : new String[]{"gedcom551", "gedcom7"}){
			export(source, exporter, "periods-" + exporter + ".ged", ExportOptions.everything());
			final FLEFModel back = importFile("gedcom", directory.resolve("periods-" + exporter + ".ged"));

			for(final String tag : new String[]{"valid_from", "valid_to", "part", "type", "not_before", "not_after", "note", "value"})
				Assertions.assertEquals(count(source, tag), count(back, tag), exporter + ": " + tag);
			Assertions.assertTrue(count(source, "valid_from") > 0);
		}
	}

	/** A Gregorian date before the reform is marked, so that it is not read back as Julian, and the name type of GEDCOM 7.0 is uppercase. */
	@Test
	void aGregorianDateBeforeTheReformAndANameTypeAreWrittenAsTheFormatWants() throws IOException{
		final String gedcom = String.join("\n",
			"0 HEAD", "1 GEDC", "2 VERS 5.5.1", "2 FORM LINEAGE-LINKED", "1 CHAR UTF-8",
			"0 @I1@ INDI", "1 NAME Mary /Rossi/", "2 TYPE maiden", "1 SEX F", "1 BIRT", "2 DATE @#DGREGORIAN@ 5 MAR 1500",
			"0 TRLR", "");
		final Path file = directory.resolve("early.ged");
		Files.writeString(file, gedcom, StandardCharsets.UTF_8);
		final FLEFModel source = importFile("gedcom", file);

		for(final String exporter : new String[]{"gedcom551", "gedcom7"}){
			final String name = "early-" + exporter + ".ged";
			export(source, exporter, name, ExportOptions.everything());
			final String text = Files.readString(directory.resolve(name), StandardCharsets.UTF_8);

			//GEDCOM 7 has the calendar as a word (no escape), 5.5.1 as an escape
			Assertions.assertTrue(text.contains(exporter.equals("gedcom7")? "2 DATE GREGORIAN 5 MAR 1500": "2 DATE @#DGREGORIAN@ 5 MAR 1500"), exporter + ": " + text);
			Assertions.assertTrue(text.contains(exporter.equals("gedcom7")? "2 TYPE MAIDEN": "2 TYPE maiden"), exporter + ": " + text);
			final FLEFModel back = importFile("gedcom", directory.resolve(name));
			final ExportDate.Value birth = dateOf(back, idOfName(back, "Mary"), EventReader.ENUM_TYPE_BIRTH);
			Assertions.assertNotNull(birth);
			Assertions.assertEquals(ExportDate.CALENDAR_GREGORIAN, birth.first().calendar(), exporter);
		}
	}

	/** Everything the Gramps importer puts in FLEF comes back from the exporter. */
	@Test
	void whatTheGrampsImporterMapsIsWrittenBack() throws IOException{
		final String gramps = String.join("\n",
			"<?xml version=\"1.0\" encoding=\"UTF-8\"?>",
			"<database xmlns=\"http://gramps-project.org/xml/1.7.2/\">",
			"<header><created date=\"2020-01-01\" version=\"5.1.0\"/><researcher><resname>Tester</resname><resemail>t@example.org</resemail></researcher></header>",
			"<events>",
			"<event handle=\"_e1\" id=\"E0001\"><type>Birth</type><dateval val=\"1850-03-12\"/><citationref hlink=\"_c1\"/></event>",
			"<event handle=\"_e2\" id=\"E0002\"><type>Marriage</type><dateval val=\"1872-01-01\"/></event>",
			"<event handle=\"_e3\" id=\"E0003\"><type>Occupation</type><description>Farmer</description></event>",
			"<event handle=\"_e4\" id=\"E0004\"><type>Death</type><dateval val=\"1500-03-26\" cformat=\"Julian\" newyear=\"Mar25\"/></event>",
			"</events>",
			"<people>",
			"<person handle=\"_p1\" id=\"I0001\"><gender>M</gender>",
			"<name type=\"Birth Name\"><first>John</first><surname primary=\"1\">Smith</surname><nick>Johnny</nick><familynick>The Smiths</familynick>",
			"<datespan start=\"1860-01-01\" stop=\"1861-01-01\"/></name>",
			"<eventref hlink=\"_e1\" role=\"Primary\"/><eventref hlink=\"_e3\" role=\"Primary\"/><eventref hlink=\"_e4\" role=\"Primary\"/>",
			"<eventref hlink=\"_e2\" role=\"Witness\"><citationref hlink=\"_c1\"/></eventref>",
			"<objref hlink=\"_o1\"/><attribute type=\"Number of Children\" value=\"3\"/>",
			"<personref hlink=\"_p2\" rel=\"Godfather\"><citationref hlink=\"_c1\"/></personref><noteref hlink=\"_n1\"/></person>",
			"<person handle=\"_p2\" id=\"I0002\"><gender>F</gender><name type=\"Birth Name\"><first>Mary</first><surname primary=\"1\">Rossi</surname></name></person>",
			"</people>",
			"<families><family handle=\"_f1\" id=\"F0001\"><rel type=\"Civil Union\"/><father hlink=\"_p1\"/><mother hlink=\"_p2\"/>",
			"<eventref hlink=\"_e2\" role=\"Family\"/><attribute type=\"Number of Children\" value=\"2\"/></family></families>",
			"<citations><citation handle=\"_c1\" id=\"C0001\"><page>p. 3</page><confidence>3</confidence><sourceref hlink=\"_s1\"/></citation></citations>",
			"<sources><source handle=\"_s1\" id=\"S0001\"><stitle>Parish book</stitle><sabbrev>PB</sabbrev>",
			"<srcattribute type=\"Type\" value=\"church register\"/><reporef hlink=\"_r1\" callno=\"A1\" medium=\"Book\"/></source></sources>",
			"<objects><object handle=\"_o1\" id=\"O0001\"><file src=\"a.jpg\" mime=\"image/jpeg\" description=\"Portrait\"/><dateval val=\"1900-01-01\"/></object></objects>",
			"<repositories><repository handle=\"_r1\" id=\"R0001\"><rname>Archive</rname><type>Archive</type></repository></repositories>",
			"<notes><note handle=\"_n1\" id=\"N0001\" type=\"Research\"><text>Some bold text</text>",
			"<style name=\"bold\"><range start=\"5\" end=\"9\"/></style></note></notes>",
			"</database>", "");
		final Path file = directory.resolve("features.gramps");
		Files.writeString(file, gramps, StandardCharsets.UTF_8);
		final FLEFModel source = importFile("gramps", file);

		export(source, "gramps", "back.gramps", ExportOptions.everything());
		final FLEFModel back = importFile("gramps", directory.resolve("back.gramps"));

		for(final String tag : new String[]{"evidence", "role", "kind", "valid_from", "valid_to", "preferred_image", "locator", "title",
				"note", "media_part", "submitter", "contact", "calendar"})
			Assertions.assertEquals(count(source, tag), count(back, tag), tag);
		for(final String type : new String[]{"INDIVIDUAL", "INDIVIDUAL_ATTRIBUTE", "GROUP", "GROUP_ATTRIBUTE", "EVENT", "EVENT_PARTICIPATION",
				"RELATIONSHIP", "MEDIA", "SOURCE", "REPOSITORY"})
			Assertions.assertEquals(source.getRecordsByType(type).size(), back.getRecordsByType(type).size(), type);
		Assertions.assertEquals(1, source.getRecordsByType("GROUP_ATTRIBUTE").size());
		Assertions.assertTrue(source.getRecordsByType("RELATIONSHIP").stream()
			.anyMatch(relationship -> "Godfather".equals(FLEFRecordHelper.getChildValue(relationship, "role"))));
	}

	private static int count(final FLEFModel model, final String tag){
		int count = 0;
		for(final FLEFRecord record : model.getRecords())
			count += count(record, tag);
		return count;
	}

	private static int count(final FLEFRecord record, final String tag){
		int count = 0;
		for(final FLEFRecord child : record.getChildren()){
			if(tag.equals(child.getTag()))
				count ++;
			count += count(child, tag);
		}
		return count;
	}

	@Test
	void theSummaryTellsWhatWasKept() throws IOException{
		final FLEFModel source = importGedcom();
		final ExportReport report = export(source, "gedcom551", "out.ged", ExportOptions.everything());

		Assertions.assertEquals(100, report.line(ExportCategory.INDIVIDUALS).percent());
		Assertions.assertEquals(100, report.line(ExportCategory.SOURCES).percent());
		Assertions.assertTrue(report.line(ExportCategory.RESEARCH_QUESTIONS).isUnsupported());
		Assertions.assertTrue(report.text().contains("%"), report.text());
	}

	@Test
	void withoutSourcesAndMediaTheSummaryShowsThemAsExcluded() throws IOException{
		final FLEFModel source = importGedcom();
		final ExportOptions options = new ExportOptions(ExportScope.WHOLE_TREE, null, null, null, null, false, SourceLevel.NONE);
		final ExportReport report = export(source, "gramps", "out.gramps", options);

		Assertions.assertTrue(report.line(ExportCategory.SOURCES).excluded());
		Assertions.assertTrue(report.line(ExportCategory.MEDIA).excluded());
	}

	@Test
	void aPersonAndTheRelativesAreEnoughToKeepTheFamily() throws IOException{
		final FLEFModel source = importGedcom();
		final String paul = idOfName(source, "Paul");
		final ExportOptions options = new ExportOptions(ExportScope.PERSON_AND_RELATIVES, paul, null, null, null, true, SourceLevel.FULL);

		final FLEFModel prepared = ExportPreparer.prepare(source, options).model();

		Assertions.assertEquals(3, prepared.getRecordsByType(IndividualReader.TYPE).size(), "his parents come with him");
	}

	@Test
	void theFormatsOfTheExportersAreTheKnownOnes(){
		final List<String> ids = FileExporters.available().stream()
			.map(FileExporter::id)
			.toList();

		Assertions.assertEquals(FileExporters.KNOWN.stream().map(FileExporters.Known::id).toList(), ids);
		Assertions.assertEquals("exporter-gramps.jar", FileExporters.pluginFileName("gramps"));
	}


	private void assertRoundTrip(final String exporterId, final String importerId, final String extension) throws IOException{
		final FLEFModel source = importGedcom();
		export(source, exporterId, "out." + extension, ExportOptions.everything());

		final FileImporter importer = FileImporters.available().stream()
			.filter(candidate -> candidate.id().equals(importerId))
			.findFirst()
			.orElseThrow();
		final FLEFModel back = importer.read(directory.resolve("out." + extension), (percent, message) -> {});

		Assertions.assertEquals(3, back.getRecordsByType(IndividualReader.TYPE).size());
		Assertions.assertEquals(1, ExportView.of(back).families().size());
		Assertions.assertEquals(1, back.getRecordsByType(SourceReader.TYPE).size());

		final String john = idOfName(back, "John");
		Assertions.assertNotNull(john);
		final ExportDate.Value birth = dateOf(back, john, EventReader.ENUM_TYPE_BIRTH);
		Assertions.assertNotNull(birth);
		Assertions.assertEquals(1850, birth.first().year());
		Assertions.assertEquals(3, birth.first().month());
		Assertions.assertEquals(12, birth.first().day());

		final ExportDate.Value approximate = dateOf(back, idOfName(back, "Paul"), EventReader.ENUM_TYPE_BIRTH);
		Assertions.assertNotNull(approximate);
		Assertions.assertEquals(ExportDate.Kind.BOUNDED, approximate.kind());
		Assertions.assertEquals(1875, approximate.first().year());
		Assertions.assertEquals(1880, approximate.second().year());

		Assertions.assertEquals(1, ExportView.of(back).attributesOf(john).size()
			+ (int)ExportView.of(back).eventsOf(john).stream().filter(use -> "occupation".equals(use.type())).count(),
			"the occupation is kept, as an attribute or as an event");
	}

	private static FLEFModel importFile(final String importerId, final Path file) throws IOException{
		return FileImporters.available().stream()
			.filter(candidate -> candidate.id().equals(importerId))
			.findFirst()
			.orElseThrow()
			.read(file, (percent, message) -> {});
	}

	private FLEFModel importGedcom() throws IOException{
		final Path file = directory.resolve("source.ged");
		Files.writeString(file, GEDCOM, StandardCharsets.UTF_8);
		final FileImporter importer = FileImporters.available().stream()
			.filter(candidate -> candidate.id().equals("gedcom"))
			.findFirst()
			.orElseThrow();
		return importer.read(file, (percent, message) -> {});
	}

	private ExportReport export(final FLEFModel model, final String exporterId, final String fileName, final ExportOptions options)
			throws IOException{
		final FileExporter exporter = FileExporters.available().stream()
			.filter(candidate -> candidate.id().equals(exporterId))
			.findFirst()
			.orElseThrow();
		final FLEFModel prepared = ExportPreparer.prepare(model, options).model();
		return exporter.export(prepared, directory.resolve(fileName), options, (percent, message) -> {});
	}

	private static String idOfName(final FLEFModel model, final String given){
		for(final FLEFRecord individual : model.getRecordsByType(IndividualReader.TYPE)){
			final String name = IndividualReader.extractPrimaryFullname(individual);
			if(name != null && name.contains(given))
				return individual.getId();
		}
		return null;
	}

	private static ExportDate.Value dateOf(final FLEFModel model, final String individualId, final String eventType){
		for(final ExportView.EventUse use : ExportView.of(model).eventsOf(individualId))
			if(eventType.equals(use.type()))
				return ExportDate.read(FLEFRecordHelper.findChild(use.event(), EventReader.TAG_DATE));
		return null;
	}

}
