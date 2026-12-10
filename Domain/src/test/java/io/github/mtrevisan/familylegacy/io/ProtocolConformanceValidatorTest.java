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
package io.github.mtrevisan.familylegacy.io;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.grammar.FLEFGrammarParser;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.FLEFGrammar;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.ScalarChecks;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.quality.ConsistencyService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;


/** The checks of the protocol that the validator makes beyond the shape of the file: kinds of the references, ids, scalar types... */
class ProtocolConformanceValidatorTest{

	private static final String AUDIT = "\taudit.creation.date 2020-01-01T00:00:00Z\n";

	private static FLEFGrammar grammar;


	@BeforeAll
	static void loadGrammar() throws IOException{
		try(final InputStream is = ProtocolConformanceValidatorTest.class.getResourceAsStream("/gedg/flef_0.2.0.gedg")){
			grammar = FLEFGrammarParser.parse(new String(is.readAllBytes(), StandardCharsets.UTF_8));
		}
	}


	private static FLEFModel parse(final String text){
		return new FLEFParser().parse(text);
	}

	private static List<String> messages(final FLEFModel model, final String fragment){
		final FLEFValidator validator = new FLEFValidator(grammar);
		final List<String> all = new java.util.ArrayList<>();
		all.addAll(validator.validateSchema(model));
		all.addAll(validator.validateIntegrity(model));
		all.addAll(validator.validateBusinessRules(model));
		return all.stream()
			.filter(message -> message.contains(fragment))
			.toList();
	}

	private static List<FLEFValidator.ValidationError> warnings(final String text){
		return new FLEFValidator(grammar).validateWarningsStructured(parse(text));
	}

	private static String relationship(final String subjectId, final String targetId){
		return "individual I1 {\n" + AUDIT + "}\nplace P1 {\n" + AUDIT + "}\n"
			+ "relationship R1 {\n\tsubject.individual " + subjectId + "\n\ttarget.individual " + targetId + "\n\ttype biological_child\n"
			+ AUDIT + "}\n";
	}

	private static String date(final String kind, final String first, final String second, final String firstTag, final String secondTag){
		return "individual I1 {\n" + AUDIT + "}\n"
			+ "event E1 {\n\ttype birth\n\tdate.value." + kind + " {\n"
			+ "\t\t" + firstTag + " {\n\t\t\tvalue.full_date " + first + "\n\t\t\tcalendar gregorian\n\t\t}\n"
			+ "\t\t" + secondTag + " {\n\t\t\tvalue.full_date " + second + "\n\t\t\tcalendar gregorian\n\t\t}\n"
			+ "\t}\n" + AUDIT + "}\n";
	}


	/* ---- Xref<Kind> ---- */

	@Test
	void aReferenceToARecordOfTheRightKindIsAccepted(){
		Assertions.assertTrue(messages(parse(relationship("I1", "I1")), "points to a record of kind").isEmpty());
	}

	@Test
	void aReferenceToARecordOfAnotherKindIsAnError(){
		final List<String> found = messages(parse(relationship("I1", "P1")), "points to a record of kind");

		Assertions.assertFalse(found.isEmpty());
		Assertions.assertTrue(found.getFirst().contains("'P1'") && found.getFirst().contains("place"), found.getFirst());
	}

	@Test
	void theKindIsCheckedCaseInsensitively(){
		final FLEFModel model = parse("INDIVIDUAL I1 {\n" + AUDIT + "}\nplace P1 {\n" + AUDIT + "}\n"
			+ "RELATIONSHIP R1 {\n\tsubject.INDIVIDUAL I1\n\ttarget.individual I1\n\ttype biological_child\n" + AUDIT + "}\n");

		Assertions.assertTrue(messages(model, "points to a record of kind").isEmpty());
	}

	@Test
	void theKindIsCheckedByTheIntegrityPhaseToo(){
		final List<String> found = new FLEFValidator(grammar).validateIntegrity(parse(relationship("I1", "P1")));

		Assertions.assertEquals(1, found.stream()
			.filter(message -> message.contains("points to a record of kind"))
			.count());
	}


	/* ---- Ids ---- */

	@Test
	void twoIdsThatDifferOnlyInCaseAreAnError(){
		final FLEFModel model = parse("individual abc {\n" + AUDIT + "}\nindividual ABC {\n" + AUDIT + "}\n");

		final List<String> found = messages(model, "differ only in case");
		Assertions.assertEquals(1, found.size(), found.toString());
	}

	@Test
	void anIdThatDoesNotMatchThePatternIsAnError(){
		final FLEFModel model = parse("individual 1abc {\n" + AUDIT + "}\nindividual ok_1-2 {\n" + AUDIT + "}\n");

		final List<String> found = messages(model, "Invalid record ID");
		Assertions.assertEquals(1, found.size(), found.toString());
		Assertions.assertTrue(found.getFirst().contains("1abc"));
	}


	/* ---- scalar types ---- */

	@Test
	void theScalarTypesAcceptTheirValues(){
		Assertions.assertNull(ScalarChecks.problem(ScalarChecks.TYPE_DATE_TIME, "2026-08-09T10:20:30Z"));
		Assertions.assertNull(ScalarChecks.problem(ScalarChecks.TYPE_DATE_TIME, "2026-08-09T10:20:30+02:00"));
		Assertions.assertNull(ScalarChecks.problem(ScalarChecks.TYPE_SEMVER, "0.2.0"));
		Assertions.assertNull(ScalarChecks.problem(ScalarChecks.TYPE_SEMVER, "1.0.0-rc.1+build.5"));
		Assertions.assertNull(ScalarChecks.problem(ScalarChecks.TYPE_INT, "12"));
		Assertions.assertNull(ScalarChecks.problem(ScalarChecks.TYPE_DURATION, "P2Y"));
		Assertions.assertNull(ScalarChecks.problem(ScalarChecks.TYPE_DURATION, "PT15M32S"));
		Assertions.assertNull(ScalarChecks.problem(ScalarChecks.TYPE_URI, "https://example.org/a.jpg"));
		Assertions.assertNull(ScalarChecks.problem(ScalarChecks.TYPE_URI, "photos/a.jpg"));
		Assertions.assertNull(ScalarChecks.problem(ScalarChecks.TYPE_LOCALE_CODE, "pt-BR"));
		Assertions.assertNull(ScalarChecks.problem(ScalarChecks.TYPE_LOCALE_CODE, "x-myvar"));
		Assertions.assertNull(ScalarChecks.problem(ScalarChecks.TYPE_COORD, "+45.4386+012.3352/"));
		Assertions.assertNull(ScalarChecks.problem(ScalarChecks.TYPE_COORD, "45.65, 12.21"));
		Assertions.assertNull(ScalarChecks.problem(ScalarChecks.TYPE_ID, "I12"));
	}

	@Test
	void theScalarTypesRefuseWhatIsNotTheirValue(){
		Assertions.assertNotNull(ScalarChecks.problem(ScalarChecks.TYPE_DATE_TIME, "2026-08-09"));
		Assertions.assertNotNull(ScalarChecks.problem(ScalarChecks.TYPE_DATE_TIME, "2026-08-09T10:20:30"));
		Assertions.assertNotNull(ScalarChecks.problem(ScalarChecks.TYPE_DATE_TIME, "2026-13-09T10:20:30Z"));
		Assertions.assertNotNull(ScalarChecks.problem(ScalarChecks.TYPE_SEMVER, "1.0"));
		Assertions.assertNotNull(ScalarChecks.problem(ScalarChecks.TYPE_INT, "1.5"));
		Assertions.assertNotNull(ScalarChecks.problem(ScalarChecks.TYPE_DURATION, "2 years"));
		Assertions.assertNotNull(ScalarChecks.problem(ScalarChecks.TYPE_DURATION, "PT"));
		Assertions.assertNotNull(ScalarChecks.problem(ScalarChecks.TYPE_URI, "http://[bad"));
		Assertions.assertNotNull(ScalarChecks.problem(ScalarChecks.TYPE_LOCALE_CODE, "en_US"));
		Assertions.assertNotNull(ScalarChecks.problem(ScalarChecks.TYPE_COORD, "somewhere"));
		Assertions.assertNotNull(ScalarChecks.problem(ScalarChecks.TYPE_COORD, "+95.0+012.0/"));
		Assertions.assertNotNull(ScalarChecks.problem(ScalarChecks.TYPE_ID, "1abc"));
	}

	@Test
	void aWrongDateTimeOfTheFileIsAnErrorOfTheValidator(){
		final FLEFModel model = parse("individual I1 {\n\taudit.creation.date 2020-01-01\n}\n");

		final List<String> found = messages(model, "Invalid DateTime value");
		Assertions.assertEquals(1, found.size(), found.toString());
	}

	@Test
	void aWrongSemVerOfTheHeaderIsAnErrorOfTheValidator(){
		final String header = "header {\n\tprotocol {\n\t\tname Family LEgacy Format\n\t\tversion 0.2\n\t}\n\tdate 2020-01-01T00:00:00Z\n}\n";

		Assertions.assertEquals(1, messages(parse(header), "Invalid SemVer value").size());
		Assertions.assertTrue(messages(parse(header.replace("0.2\n", "0.2.0\n")), "Invalid SemVer value").isEmpty());
	}

	@Test
	void theProtocolNameMustBeTheOfTheProtocol(){
		final String header = "header {\n\tprotocol {\n\t\tname Other Format\n\t\tversion 0.2.0\n\t}\n\tdate 2020-01-01T00:00:00Z\n}\n";

		Assertions.assertEquals(1, messages(parse(header), "Invalid protocol name").size());
		Assertions.assertTrue(messages(parse(header.replace("Other Format", "Family LEgacy Format")), "Invalid protocol name").isEmpty());
	}

	@Test
	void aPageMustBeAtLeastOneAndADecadeAMultipleOfTen(){
		Assertions.assertEquals(1, messages(parse("individual I1 {\n" + AUDIT + "}\n"
			+ "event E1 {\n\ttype birth\n\tdate.value.point {\n\t\tvalue.decade 1495\n\t\tcalendar gregorian\n\t}\n" + AUDIT + "}\n"),
			"Invalid decade").size());
		Assertions.assertTrue(messages(parse("event E1 {\n\ttype birth\n\tdate.value.point {\n\t\tvalue.decade 1490\n\t\tcalendar gregorian\n\t}\n"
			+ AUDIT + "}\n"), "Invalid decade").isEmpty());
	}


	/* ---- the location of a media ---- */

	@Test
	void aPathOfTheFileSystemAsMediaLocationIsAWarningNotAnError(){
		final String media = "media M1 {\n\turi C:\\photos\\a b.jpg\n\tkind image\n" + AUDIT + "}\n";

		Assertions.assertTrue(messages(parse(media), "Invalid Uri").isEmpty());
		final List<FLEFValidator.ValidationError> found = warnings(media).stream()
			.filter(w -> FLEFValidator.KIND_MEDIA_URI_PATH.equals(w.kind()))
			.toList();
		Assertions.assertEquals(1, found.size());
		Assertions.assertEquals(FLEFValidator.Severity.WARNING, found.getFirst().severity());
		Assertions.assertTrue(found.getFirst().message().contains("C:\\photos\\a b.jpg"));
		Assertions.assertTrue(warnings("media M1 {\n\turi https://example.org/a.jpg\n\tkind image\n" + AUDIT + "}\n").stream()
			.noneMatch(w -> FLEFValidator.KIND_MEDIA_URI_PATH.equals(w.kind())));
		Assertions.assertEquals(1, messages(parse("media M1 {\n\turi http://[bad\n\tkind image\n" + AUDIT + "}\n"), "Invalid Uri").size());
	}

	@Test
	void aPlainDateAsDateTimeTellsHowToFixIt(){
		Assertions.assertTrue(ScalarChecks.problem(ScalarChecks.TYPE_DATE_TIME, "2026-08-09").contains("2026-01-01T00:00:00Z"));
	}

	@Test
	void theMessagesOfTheValidationAreLocalised(){
		final String text = I18N.tf("text.validate.message.enum_invalid", "x", "records.event.type", "[a, b]", "event E1");

		Assertions.assertEquals("Invalid enum value 'x' at 'records.event.type'. Allowed: [a, b], record event E1", text);
		Assertions.assertEquals("Invalid decade '1495': a decade is identified by its starting year, a multiple of 10",
			I18N.tf("text.validate.message.decade_invalid", "1495", "10"));
	}


	/* ---- custom values of an enumeration ---- */

	@Test
	void aCustomValueMustMatchThePattern(){
		final String individual = "individual I1 {\n" + AUDIT + "}\n";

		Assertions.assertEquals(1, messages(parse(individual + "event E1 {\n\ttype Not Valid\n" + AUDIT + "}\n"), "Invalid custom value").size());
		Assertions.assertTrue(messages(parse(individual + "event E1 {\n\ttype myapp:military_archive\n" + AUDIT + "}\n"),
			"Invalid custom value").isEmpty());
		Assertions.assertTrue(messages(parse(individual + "event E1 {\n\ttype birth\n" + AUDIT + "}\n"), "Invalid custom value").isEmpty());
	}

	@Test
	void aCustomValueNearAMemberIsAWarning(){
		final String individual = "individual I1 {\n" + AUDIT + "}\n";

		final List<FLEFValidator.ValidationError> near = warnings(individual + "event E1 {\n\ttype birht_\n" + AUDIT + "}\n");
		Assertions.assertTrue(near.stream().noneMatch(w -> FLEFValidator.KIND_ENUM_NEAR_MISS.equals(w.kind())), "birht_ is too far");

		final List<FLEFValidator.ValidationError> found = warnings(individual + "event E1 {\n\ttype birt\n" + AUDIT + "}\n").stream()
			.filter(w -> FLEFValidator.KIND_ENUM_NEAR_MISS.equals(w.kind()))
			.toList();
		Assertions.assertEquals(1, found.size());
		Assertions.assertEquals(FLEFValidator.Severity.WARNING, found.getFirst().severity());
		Assertions.assertTrue(warnings(individual + "event E1 {\n\ttype myapp:birt\n" + AUDIT + "}\n").stream()
			.noneMatch(w -> FLEFValidator.KIND_ENUM_NEAR_MISS.equals(w.kind())), "a prefixed custom value is deliberate");
		Assertions.assertTrue(warnings(individual + "event E1 {\n\ttype birth\n" + AUDIT + "}\n").stream()
			.noneMatch(w -> FLEFValidator.KIND_ENUM_NEAR_MISS.equals(w.kind())));
	}


	/* ---- dates ---- */

	@Test
	void aBoundedDateWithTheBoundsInTheWrongOrderIsAnError(){
		Assertions.assertEquals(1, messages(parse(date("bounded", "1 JAN 1910", "1 JAN 1900", "not_before", "not_after")),
			"NOT_AFTER must not be before NOT_BEFORE").size());
		Assertions.assertTrue(messages(parse(date("bounded", "1 JAN 1900", "1 JAN 1910", "not_before", "not_after")),
			"must not be before").isEmpty());
	}

	@Test
	void aSpanningDateWithTheBoundsInTheWrongOrderIsAnError(){
		Assertions.assertEquals(1, messages(parse(date("spanning", "1 JAN 1910", "1 JAN 1900", "from", "to")),
			"TO must not be before FROM").size());
		Assertions.assertTrue(messages(parse(date("spanning", "1 JAN 1900", "1 JAN 1900", "from", "to")), "must not be before").isEmpty());
	}

	@Test
	void aUncertainBoundIsNotJudgedWhenItsDaysOverlap(){
		//1900 as a year covers the whole year: a day of 1900 is not after it
		Assertions.assertTrue(messages(parse(date("bounded", "5 MAY 1900", "1900", "not_before", "not_after")), "must not be before").isEmpty());
	}


	/* ---- constraints of the grammar ---- */

	@Test
	void theCulturalNormIsRequiredForAConventionalBasisAndForbiddenOtherwise(){
		final String individual = "individual I1 {\n" + AUDIT + "}\ncultural_norm C1 {\n" + AUDIT + "}\n";
		final String conventional = individual + "event E1 {\n\ttype birth\n\tdate.value.point {\n\t\tvalue.full_date 1900\n\t\tcalendar gregorian\n"
			+ "\t\tapproximate.basis conventional\n\t}\n" + AUDIT + "}\n";

		Assertions.assertEquals(1, messages(parse(conventional), "field 'cultural_norm' is required").size());
		Assertions.assertTrue(messages(parse(conventional.replace("approximate.basis conventional\n",
			"approximate.basis conventional\n\t\tapproximate.cultural_norm C1\n")), "cultural_norm").isEmpty());
		Assertions.assertEquals(1, messages(parse(conventional.replace("approximate.basis conventional\n",
			"approximate.basis stated\n\t\tapproximate.cultural_norm C1\n")), "field 'cultural_norm' is allowed only").size());
	}

	@Test
	void thePrivacyReasonOfAPublicPrivacyIsAWarning(){
		final String privacy = "individual I1 {\n\tprivacy.level public\n\tprivacy.reason copyright\n" + AUDIT + "}\n";

		final List<FLEFValidator.ValidationError> found = warnings(privacy).stream()
			.filter(w -> FLEFValidator.KIND_PRIVACY_REASON_PUBLIC.equals(w.kind()))
			.toList();
		Assertions.assertEquals(1, found.size());
		Assertions.assertEquals(FLEFValidator.Severity.WARNING, found.getFirst().severity());
		Assertions.assertTrue(warnings(privacy.replace("public", "restricted")).stream()
			.noneMatch(w -> FLEFValidator.KIND_PRIVACY_REASON_PUBLIC.equals(w.kind())));
	}


	/* ---- the graph rules of ConsistencyService ---- */

	private static List<ConsistencyService.Issue> issues(final String text, final String kind){
		return ConsistencyService.check(parse(text)).issues().stream()
			.filter(issue -> kind.equals(issue.kind()))
			.toList();
	}

	@Test
	void theParentActivitiesMustBeAcyclic(){
		final String text = "research_activity A1 {\n\tparent_activity A2\n" + AUDIT + "}\nresearch_activity A2 {\n\tparent_activity A1\n" + AUDIT + "}\n"
			+ "research_activity A3 {\n\tparent_activity A1\n" + AUDIT + "}\n";

		final List<ConsistencyService.Issue> found = issues(text, "activity_cycle");
		Assertions.assertEquals(1, found.size());
		Assertions.assertEquals(ConsistencyService.Severity.ERROR, found.getFirst().severity());
		Assertions.assertTrue(issues(text.replace("parent_activity A1\n" + AUDIT + "}\nresearch_activity A3", "\n" + AUDIT + "}\nresearch_activity A3"),
			"activity_cycle").isEmpty());
	}

	@Test
	void anIdentityHypothesisIsUniquePerUnorderedPair(){
		final String base = "individual I1 {\n" + AUDIT + "}\nindividual I2 {\n" + AUDIT + "}\n"
			+ "identity_hypothesis H1 {\n\tidentity.individual I1\n\tidentity.individual I2\n" + AUDIT + "}\n";
		final String duplicate = base + "identity_hypothesis H2 {\n\tidentity.individual I2\n\tidentity.individual I1\n" + AUDIT + "}\n";

		final List<ConsistencyService.Issue> found = issues(duplicate, "identity_duplicate");
		Assertions.assertEquals(1, found.size(), found.toString());
		Assertions.assertEquals(ConsistencyService.Severity.WARNING, found.getFirst().severity());
		Assertions.assertTrue(issues(base, "identity_duplicate").isEmpty());
	}

	@Test
	void successorOfIsNotAssertedWithAMergerBetweenTheSamePlaces(){
		final String places = "place P1 {\n" + AUDIT + "}\nplace P2 {\n" + AUDIT + "}\n";
		final String merged = places + "place_relationship R1 {\n\tsubject.place P1\n\ttarget.place P2\n\ttype merged_from\n" + AUDIT + "}\n";
		final String both = merged + "place_relationship R2 {\n\tsubject.place P1\n\ttarget.place P2\n\ttype successor_of\n" + AUDIT + "}\n";

		final List<ConsistencyService.Issue> found = issues(both, "succession_redundant");
		Assertions.assertEquals(1, found.size(), found.toString());
		Assertions.assertEquals("R2", found.getFirst().recordId());
		Assertions.assertEquals(ConsistencyService.Severity.ERROR, found.getFirst().severity());
		Assertions.assertTrue(issues(merged, "succession_redundant").isEmpty());
	}

	@Test
	void anUnusualContextImpactIsAWarning(){
		final String base = "cultural_norm C1 {\n" + AUDIT + "}\nhistoric_event H1 {\n" + AUDIT + "}\n";
		final String unusual = base + "context_impact X1 {\n\tcontext.cultural_norm C1\n\ttarget.individual I1\n\timpact_type causes\n" + AUDIT + "}\n";
		final String usual = base + "context_impact X1 {\n\tcontext.cultural_norm C1\n\ttarget.individual I1\n\timpact_type constrains\n" + AUDIT + "}\n";
		final String unusualEvent = base + "context_impact X1 {\n\tcontext.historic_event H1\n\ttarget.individual I1\n\timpact_type constrains\n"
			+ AUDIT + "}\n";
		final String custom = base + "context_impact X1 {\n\tcontext.historic_event H1\n\ttarget.individual I1\n\timpact_type myapp:whatever\n"
			+ AUDIT + "}\n";

		Assertions.assertEquals(1, issues(unusual, "context_impact_unusual").size());
		Assertions.assertEquals(ConsistencyService.Severity.WARNING, issues(unusual, "context_impact_unusual").getFirst().severity());
		Assertions.assertTrue(issues(usual, "context_impact_unusual").isEmpty());
		Assertions.assertEquals(1, issues(unusualEvent, "context_impact_unusual").size());
		Assertions.assertTrue(issues(custom, "context_impact_unusual").isEmpty());
	}

}
