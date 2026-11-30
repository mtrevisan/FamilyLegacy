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
package io.github.mtrevisan.familylegacy.ai.history.veneto;

import io.github.mtrevisan.familylegacy.ai.history.HistoryPack;
import io.github.mtrevisan.familylegacy.externalcontext.HistoricalFact;
import io.github.mtrevisan.familylegacy.externalcontext.HistorySource;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;


/** The historical dataset of the Veneto: its integrity, and the published reference dates it must give back. */
class VenetoDatasetTest{

	private static final HistoryPack HISTORY = HistoryPack.fromResources("/history/veneto/", VenetoDatasetTest.class);
	private static final Set<String> KINDS = Set.of("state", "administration", "diocese", "civil_registration", "archive", "war", "epidemic",
		"famine", "migration", "legal_reform", "political_change", "territorial_change", "natural_disaster", "economic_crisis",
		"religious_reform", "social_movement", "pandemic", "scientific_discovery");


	private static List<String> titles(final List<HistoricalFact> facts){
		return facts.stream()
			.map(HistoricalFact::title)
			.toList();
	}

	private static String state(final String place, final int year){
		return HISTORY.jurisdictions(place, year).stream()
			.filter(fact -> fact.kind().equals("state"))
			.map(HistoricalFact::title)
			.reduce((a, b) -> a + " + " + b)
			.orElse("(none)");
	}


	/* ======================================================================
	 *                          The integrity of the data
	 * ====================================================================== */

	@Test
	void thePackIsListedInTheIndexOfTheJarSoThatTheEngineFindsIt() throws Exception{
		try(final java.io.InputStream is = VenetoDatasetTest.class.getResourceAsStream("/history/packs.txt")){
			Assertions.assertEquals("veneto", new String(is.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).strip());
		}
		Assertions.assertEquals("veneto", HISTORY.id());
	}

	@Test
	void theDatasetSaysWhatItIsAndItsVersion(){
		Assertions.assertEquals("Veneto 1450–1900, version 1.0.0", HISTORY.description());
	}

	@Test
	void everyEntryHasASourceAnAreaAPeriodAndAUniqueIdentifier(){
		final Set<String> ids = new HashSet<>();
		final List<String> problems = new ArrayList<>();
		for(final HistoricalFact fact : HISTORY.entries()){
			if(!ids.add(fact.id()))
				problems.add(fact.id() + ": identifier repeated");
			if(!KINDS.contains(fact.kind()))
				problems.add(fact.id() + ": unknown kind " + fact.kind());
			if(fact.title() == null || fact.title().isBlank() || fact.detail() == null || fact.detail().isBlank())
				problems.add(fact.id() + ": no title or detail");
			if(fact.places().isEmpty())
				problems.add(fact.id() + ": no area");
			if(fact.fromYear() == null)
				problems.add(fact.id() + ": no period");
			if(fact.fromYear() != null && fact.toYear() != null && fact.fromYear() > fact.toYear())
				problems.add(fact.id() + ": ends before it starts");
			if(fact.sources().isEmpty())
				problems.add(fact.id() + ": no source");
			for(final HistorySource source : fact.sources())
				if(source == null)
					problems.add(fact.id() + ": a source that is not in sources.json");
		}
		Assertions.assertEquals(List.of(), problems);
		Assertions.assertTrue(HISTORY.entries().size() >= 35, "" + HISTORY.entries().size());
	}

	@Test
	void everySourceIsUsedHasACitationAndAnAddress(){
		final Set<String> used = new HashSet<>();
		for(final HistoricalFact fact : HISTORY.entries())
			for(final HistorySource source : fact.sources())
				used.add(source.id());

		Assertions.assertEquals(HISTORY.sourceIds(), used, "a source that nothing cites is not in the dataset");
		for(final String id : HISTORY.sourceIds()){
			final HistorySource source = HISTORY.find(id).orElseThrow().sources().getFirst();
			Assertions.assertFalse(source.citation().isBlank(), id);
			Assertions.assertTrue(source.url() != null && source.url().startsWith("http"), id);
		}
	}

	@Test
	void anEntryAndASourceAreFoundByTheirIdentifierAndAnythingElseIsNot(){
		Assertions.assertEquals("Republic of Venice", HISTORY.find("veneto.J1").orElseThrow().title());
		Assertions.assertEquals("hist:veneto.J1", HISTORY.find("veneto.J1").orElseThrow().address());
		Assertions.assertEquals("source", HISTORY.find("veneto.S4").orElseThrow().kind());
		Assertions.assertTrue(HISTORY.knows("veneto.E7"));
		Assertions.assertTrue(HISTORY.find("veneto.J99").isEmpty());
		Assertions.assertTrue(HISTORY.find(null).isEmpty());
		Assertions.assertTrue(HISTORY.find("flef:J1").isEmpty());
	}


	/* ======================================================================
	 *                          Reference dates
	 * ====================================================================== */

	@Test
	void trevisoPassesFromTheRepublicToAustriaToTheKingdomOfItalyAndToLombardyVenetia(){
		//1339 the March of Treviso comes under Venice; 1797 the end of the Republic; 1805 Pressburg; 1806 the annexation; 1815 Vienna; 1866 Italy
		Assertions.assertEquals("(none)", state("Treviso", 1338));
		Assertions.assertEquals("Republic of Venice", state("Treviso", 1339));
		Assertions.assertEquals("Republic of Venice", state("Treviso", 1630));
		Assertions.assertEquals("Republic of Venice + Austrian Empire (first Austrian rule)", state("Treviso", 1797));
		Assertions.assertEquals("Austrian Empire (first Austrian rule)", state("Treviso", 1800));
		Assertions.assertEquals("Austrian Empire (first Austrian rule)", state("Treviso", 1805));
		Assertions.assertEquals("Kingdom of Italy (Napoleonic)", state("Treviso", 1806));
		Assertions.assertEquals("Kingdom of Italy (Napoleonic)", state("Treviso", 1814));
		Assertions.assertEquals("Kingdom of Lombardy-Venetia (Austrian Empire)", state("Treviso", 1815));
		Assertions.assertEquals("Kingdom of Lombardy-Venetia (Austrian Empire)", state("Treviso", 1850));
		Assertions.assertEquals("Kingdom of Lombardy-Venetia (Austrian Empire) + Kingdom of Italy", state("Treviso", 1866));
		Assertions.assertEquals("Kingdom of Italy", state("Treviso", 1870));
		Assertions.assertEquals("Kingdom of Italy", state("Treviso", 1900));
	}

	@Test
	void theCitiesOfTheWarOfPaduaCameUnderVeniceInTheYearsTheSourcesGive(){
		Assertions.assertEquals("(none)", state("Vicenza", 1403));
		Assertions.assertEquals("Republic of Venice", state("Vicenza", 1404));
		Assertions.assertEquals("(none)", state("Belluno", 1403));
		Assertions.assertEquals("Republic of Venice", state("Belluno", 1404));
		Assertions.assertEquals("Republic of Venice", state("Feltre", 1404));
		Assertions.assertEquals("(none)", state("Padova", 1404));
		Assertions.assertEquals("Republic of Venice", state("Padua", 1405));
		Assertions.assertEquals("Republic of Venice", state("Venezia", 1450));
	}

	@Test
	void theNapoleonicDepartmentsAreTheOnesOfTheSources(){
		Assertions.assertEquals(List.of("Department of Tagliamento (capital Treviso)"),
			titles(HISTORY.jurisdictions("Treviso", 1810).stream().filter(f -> f.kind().equals("administration")).toList()));
		Assertions.assertEquals("Department of Adriatico (capital Venice)", HISTORY.jurisdictions("Venezia", 1806).stream()
			.filter(f -> f.kind().equals("administration")).findFirst().orElseThrow().title());
		Assertions.assertEquals("Department of Brenta (capital Padua)", HISTORY.jurisdictions("Padova", 1807).stream()
			.filter(f -> f.kind().equals("administration")).findFirst().orElseThrow().title());
		Assertions.assertEquals("Department of Bacchiglione (capital Vicenza)", HISTORY.jurisdictions("Vicenza", 1813).stream()
			.filter(f -> f.kind().equals("administration")).findFirst().orElseThrow().title());
		Assertions.assertEquals("Department of Piave (capital Belluno)", HISTORY.jurisdictions("Belluno", 1810).stream()
			.filter(f -> f.kind().equals("administration")).findFirst().orElseThrow().title());
		Assertions.assertTrue(HISTORY.jurisdictions("Treviso", 1820).stream().noneMatch(f -> f.kind().equals("administration")));
	}

	@Test
	void civilStatusWasKeptByTheMunicipalitiesThenByTheParishesThenByTheMunicipalitiesAgain(){
		Assertions.assertEquals(List.of("Napoleonic civil registers (stato civile napoleonico)"), titles(civil("Treviso", 1806)));
		Assertions.assertEquals(List.of("Napoleonic civil registers (stato civile napoleonico)"), titles(civil("Treviso", 1815)));
		Assertions.assertEquals(List.of("Parish registers with the value of civil registers (Austrian rule)"), titles(civil("Treviso", 1816)));
		//1871 is the year of transition: both are in force
		Assertions.assertEquals(List.of("Parish registers with the value of civil registers (Austrian rule)",
			"Italian civil registers (stato civile italiano)"), titles(civil("Treviso", 1871)));
		Assertions.assertEquals(List.of("Italian civil registers (stato civile italiano)"), titles(civil("Treviso", 1872)));
		Assertions.assertEquals(List.of(), civil("Treviso", 1805));
	}

	private static List<HistoricalFact> civil(final String place, final int year){
		return HISTORY.jurisdictions(place, year).stream()
			.filter(fact -> fact.kind().equals("civil_registration"))
			.toList();
	}

	@Test
	void theBroadestJurisdictionComesFirst(){
		final List<String> kinds = HISTORY.jurisdictions("Treviso", 1810).stream()
			.map(HistoricalFact::kind)
			.toList();

		Assertions.assertEquals(List.of("state", "administration", "civil_registration"), kinds);
		Assertions.assertEquals("Patriarchate of Venice", HISTORY.jurisdictions("Venezia", 1451).stream()
			.filter(f -> f.kind().equals("diocese")).findFirst().orElseThrow().title());
		Assertions.assertTrue(HISTORY.jurisdictions("Venezia", 1450).stream().noneMatch(f -> f.kind().equals("diocese")));
	}


	/* ======================================================================
	 *                          Places
	 * ====================================================================== */

	@Test
	void aPlaceIsRecognisedInItsCompleteNameWithoutRegardToCapitalsAndAccents(){
		Assertions.assertEquals("Republic of Venice", state("Borgo Cavalli, TREVISO, Veneto, Italia", 1700));
		Assertions.assertEquals("Republic of Venice", state("Padova, Veneto", 1700));
		Assertions.assertEquals("Republic of Venice", state("Marca Trevigiana", 1700));
		//only whole words: Trevisoli is not Treviso, and a place the dataset does not cover has nothing
		Assertions.assertEquals("(none)", state("Trevisoli", 1700));
		Assertions.assertEquals("(none)", state("Verona", 1700));
		Assertions.assertEquals("(none)", state("", 1700));
		Assertions.assertEquals("(none)", state(null, 1700));
		//the Veneto as a whole is under the states of the whole Veneto
		Assertions.assertEquals("Kingdom of Lombardy-Venetia (Austrian Empire)", state("Asolo, Veneto, Italy", 1830));
	}

	@Test
	void veniceHadItsOwnRepublicInTheRevolutionOf1848(){
		Assertions.assertEquals("Kingdom of Lombardy-Venetia (Austrian Empire) + Republic of San Marco", state("Venezia", 1848));
		Assertions.assertEquals("Kingdom of Lombardy-Venetia (Austrian Empire)", state("Treviso", 1848));
	}


	/* ======================================================================
	 *                          Events and archives
	 * ====================================================================== */

	@Test
	void theEventsOfAPlaceInTheYearsAreInOrderAndAnEventOfOneYearIsOnlyInIt(){
		Assertions.assertEquals(List.of("Fall of the Republic of Venice and the treaty of Campo Formio",
			"Treaty of Pressburg: Austria cedes the Veneto to the Kingdom of Italy"), titles(HISTORY.events("Treviso", 1797, 1805)));
		Assertions.assertEquals(List.of(), HISTORY.events("Treviso", 1798, 1804));
		Assertions.assertEquals(List.of("Plague of 1630-1631 in Venice"), titles(HISTORY.events("Venezia", 1620, 1640)));
		//the plague was in Venice
		Assertions.assertEquals(List.of(), HISTORY.events("Treviso", 1620, 1640));
		//a war of two years is in the years between
		Assertions.assertEquals(List.of("War of Padua"), titles(HISTORY.events("Padova", 1404, 1404)));
		Assertions.assertEquals(List.of("War of Padua"), titles(HISTORY.events("Vicenza", 1405, 1405)));
		Assertions.assertEquals(List.of(), HISTORY.events("Padova", 1406, 1420));
		//no place: every place
		Assertions.assertTrue(HISTORY.events(null, 1339, 1900).size() >= 12);
	}

	@Test
	void whereToLookDependsOnThePlaceAndTheTime(){
		Assertions.assertEquals(List.of("Archivio di Stato di Treviso: Napoleonic civil registers",
			"Archivio di Stato di Treviso: anagrafe, census and passports", "The Antenati portal of the Italian State Archives"),
			titles(HISTORY.archives("Treviso", 1806, 1806)));
		Assertions.assertTrue(titles(HISTORY.archives("Treviso", 1840, 1840)).contains("Parish archives"));
		Assertions.assertTrue(titles(HISTORY.archives("Treviso", 1880, 1880)).contains("Tribunale of Treviso: copy of the civil registers"));
		Assertions.assertTrue(titles(HISTORY.archives("Venezia", 1810, 1810)).contains("Archivio di Stato di Venezia: Napoleonic civil registers"));
		//before civil status there is nothing in the dataset: it does not guess
		Assertions.assertEquals(List.of(), HISTORY.archives("Treviso", 1700, 1700));
		Assertions.assertEquals(List.of(), HISTORY.archives("Verona", 1840, 1840));
	}

	@Test
	void theSameQuestionGivesTheSameAnswer(){
		Assertions.assertEquals(HISTORY.jurisdictions("Treviso", 1810), HistoryPack.fromResources("/history/veneto/", VenetoDatasetTest.class).jurisdictions("Treviso", 1810));
		Assertions.assertEquals(HISTORY.events(null, 1339, 1900), HistoryPack.fromResources("/history/veneto/", VenetoDatasetTest.class).events(null, 1339, 1900));
	}

}
