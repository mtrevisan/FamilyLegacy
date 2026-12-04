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
package io.github.mtrevisan.familylegacy.temporal;

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;


/** What happened at a place and who was there, in order, and which places contained it in each period. */
class PlaceHistoryTest{

	private static final String HEADER = """
		header {
			protocol {
				name Family LEgacy Format
				version 0.2.0
			}
			date 2026-01-01T00:00:00Z
		}
		""";

	private static final String AUDIT = "\taudit.creation.date 2020-01-01T00:00:00Z\n";

	/**
	 * Sacile (P1) was part of the province of Treviso (P3) until the end of 1866, of the province of Pordenone (P4) from 1867; Treviso
	 * is part of Veneto (P5) always, Pordenone only from 1900. The hamlet Cavolano (P6) is part of Sacile, which is in the diocese of
	 * Vittorio Veneto (P7) with no date.
	 * <pre>
	 * Mario: born 1850 in Sacile, baptised 1850 in Cavolano, witness at an undated marriage in Sacile, died 1920 in Sacile
	 * Anna:  an undated marriage in Sacile (principal), lived in Sacile from 1880 to 1890
	 * Luca:  born in Treviso
	 * </pre>
	 * The battle of Sacile (HE1) was held in 1866 in Sacile.
	 */
	private static final String FLEF = HEADER
		+ place("P1", "Sacile") + place("P3", "Treviso province") + place("P4", "Pordenone province") + place("P5", "Veneto")
		+ place("P6", "Cavolano") + place("P7", "Vittorio Veneto diocese")
		+ relation("PR1", "P1", "P3", "administrative_part_of", "1815-01-01", "1866-12-31")
		+ relation("PR2", "P1", "P4", "administrative_part_of", "1867-01-01", null)
		+ relation("PR3", "P3", "P5", "administrative_part_of", null, null)
		+ relation("PR4", "P4", "P5", "administrative_part_of", "1900-01-01", null)
		+ relation("PR5", "P6", "P1", "administrative_part_of", null, null)
		+ relation("PR6", "P1", "P7", "ecclesiastical_part_of", null, null)
		+ individual("I1", "Mario") + individual("I2", "Anna") + individual("I3", "Luca")
		+ event("E1", "birth", "1850-05-01", "P1") + participation("EP1", "E1", "I1", "principal")
		+ event("E2", "baptism", "1850-05-10", "P6") + participation("EP2", "E2", "I1", "principal")
		+ event("E3", "death", "1920-03-04", "P1") + participation("EP3", "E3", "I1", "principal")
		+ event("E4", "marriage", null, "P1") + participation("EP4", "E4", "I2", "principal") + participation("EP5", "E4", "I1", "witness")
		+ event("E5", "birth", "1840-01-01", "P3") + participation("EP6", "E5", "I3", "principal")
		+ "individual_attribute A1 {\n\tindividual I2\n\ttype residence\n\tvalue Via Roma\n\tplace.place P1\n"
		+ "\tvalid_from.value.point.value.full_date 1880-01-01\n\tvalid_to.value.point.value.full_date 1890-12-31\n" + AUDIT + "}\n"
		+ "historic_event HE1 {\n\ttype war\n\ttitle Battle of Sacile\n\tdate.value.point.value.full_date 1866-06-20\n\tplace.place P1\n}\n";


	private static String place(final String id, final String name){
		return "place " + id + " {\n\tname.value " + name + "\n\ttype city\n" + AUDIT + "}\n";
	}

	private static String relation(final String id, final String subject, final String target, final String type, final String from,
			final String to){
		final StringBuilder sb = new StringBuilder("place_relationship " + id + " {\n\tsubject.place " + subject + "\n\ttarget.place " + target
			+ "\n\ttype " + type + "\n");
		if(from != null)
			sb.append("\tvalid_from.value.point.value.full_date ").append(from).append('\n');
		if(to != null)
			sb.append("\tvalid_to.value.point.value.full_date ").append(to).append('\n');
		return sb.append(AUDIT).append("}\n").toString();
	}

	private static String individual(final String id, final String given){
		return "individual " + id + " {\n\tname {\n\t\tpart {\n\t\t\ttype given\n\t\t\tvalue " + given + "\n\t\t}\n\t}\n}\n";
	}

	private static String event(final String id, final String type, final String date, final String place){
		return "event " + id + " {\n\ttype " + type + "\n" + (date != null? "\tdate.value.point.value.full_date " + date + "\n": "")
			+ "\tplace.place " + place + "\n}\n";
	}

	private static String participation(final String id, final String eventId, final String individualId, final String role){
		return "event_participation " + id + " {\n\tevent " + eventId + "\n\tparticipant.individual " + individualId + "\n\trole " + role + "\n}\n";
	}


	private static FLEFModel model(){
		return new FLEFParser().parse(FLEF);
	}

	private static List<String> ids(final PlaceHistory.Result result){
		return result.items().stream()
			.map(item -> item.record().getId())
			.toList();
	}

	private static List<String> ids(final PlaceHistory.Era era){
		return era.containers().stream()
			.map(FLEFRecord::getId)
			.toList();
	}


	@Test
	void theChronologyIsInOrderOfDateAndTheUndatedAreLast(){
		final PlaceHistory.Result result = PlaceHistory.build(model(), "P1", false);

		//the jurisdictions from 1815 (the province of Treviso), the birth of 1850, the battle of 1866 (and the end of Treviso, undated
		//start for the diocese, that is last with the undated marriage); P6 is not taken in
		Assertions.assertEquals(List.of("PR1", "E1", "HE1", "PR2", "A1", "E3", "PR5", "PR6", "E4"), ids(result).stream()
			.filter(id -> !id.equals("PR3"))
			.toList());
		Assertions.assertEquals(0, result.insidePlaces());
	}

	@Test
	void thePlacesInsideThePlaceCountAsThePlaceWhenAskedAndSayWhereTheyAre(){
		final PlaceHistory.Result result = PlaceHistory.build(model(), "P1", true);

		Assertions.assertEquals(1, result.insidePlaces());
		Assertions.assertTrue(ids(result).contains("E2"), "the baptism in the hamlet");
		final PlaceHistory.Item baptism = result.items().stream()
			.filter(item -> item.record().getId().equals("E2"))
			.findFirst()
			.orElseThrow();
		Assertions.assertEquals(PlaceHistory.Kind.EVENT, baptism.kind());
		Assertions.assertTrue(baptism.place().contains("Cavolano"), baptism.place());
		//what is held at the place itself does not say where
		Assertions.assertEquals("", result.items().stream()
			.filter(item -> item.record().getId().equals("E1"))
			.findFirst()
			.orElseThrow()
			.place());
		//the events of the places that are not inside it are not here
		Assertions.assertFalse(ids(result).contains("E5"));
	}

	@Test
	void theKindsAndTheDatesOfTheItemsAreRead(){
		final PlaceHistory.Result result = PlaceHistory.build(model(), "P1", false);

		final PlaceHistory.Item battle = result.items().stream()
			.filter(item -> item.record().getId().equals("HE1"))
			.findFirst()
			.orElseThrow();
		Assertions.assertEquals(PlaceHistory.Kind.HISTORIC_EVENT, battle.kind());
		Assertions.assertEquals("Battle of Sacile", battle.label());
		Assertions.assertTrue(battle.isDated());

		final PlaceHistory.Item marriage = result.items().stream()
			.filter(item -> item.record().getId().equals("E4"))
			.findFirst()
			.orElseThrow();
		Assertions.assertFalse(marriage.isDated());
		Assertions.assertEquals("", marriage.date());
		Assertions.assertTrue(marriage.people().contains("I2"), marriage.people());

		final PlaceHistory.Item residence = result.items().stream()
			.filter(item -> item.record().getId().equals("A1"))
			.findFirst()
			.orElseThrow();
		Assertions.assertEquals(PlaceHistory.Kind.ATTRIBUTE, residence.kind());
		Assertions.assertEquals("Via Roma", residence.detail());

		//the jurisdictions the place has and the ones that point to it, the second marked
		final List<PlaceHistory.Item> jurisdictions = result.items().stream()
			.filter(item -> item.kind() == PlaceHistory.Kind.JURISDICTION)
			.toList();
		Assertions.assertEquals(List.of("PR1", "PR2", "PR5", "PR6"), jurisdictions.stream()
			.map(item -> item.record().getId())
			.toList());
		Assertions.assertTrue(jurisdictions.get(2).label().contains("incoming"), jurisdictions.get(2).label());
	}

	@Test
	void theResidentsAreWhoTookPartAtThePlaceWithTheirFirstAndLastDate(){
		final PlaceHistory.Result result = PlaceHistory.build(model(), "P1", false);

		//Luca was born elsewhere
		Assertions.assertEquals(List.of("I1", "I2"), result.residents().stream()
			.map(resident -> resident.individual().getId())
			.toList());
		final PlaceHistory.Resident mario = result.residents().getFirst();
		//the birth, the death and the marriage as a witness (the baptism was in the hamlet)
		Assertions.assertEquals(3, mario.facts());
		Assertions.assertFalse(mario.from().isEmpty());
		Assertions.assertFalse(mario.to().isEmpty());
		Assertions.assertNotEquals(mario.from(), mario.to());
		Assertions.assertTrue(mario.what().contains("witness"), mario.what());
		//Anna: the marriage and the residence; the dated fact is the only one with a date
		final PlaceHistory.Resident anna = result.residents().get(1);
		Assertions.assertEquals(2, anna.facts());
		Assertions.assertFalse(anna.from().isEmpty());

		Assertions.assertEquals(List.of("I1", "I2"), PlaceHistory.build(model(), "P1", true).residents().stream()
			.map(resident -> resident.individual().getId())
			.toList());
		Assertions.assertEquals(4, PlaceHistory.build(model(), "P1", true).residents().getFirst().facts());
	}

	@Test
	void theErasAreTheChainsOfContainersCutWhereARelationshipOfTheChainBeginsOrEnds(){
		final PlaceHistory.Result result = PlaceHistory.build(model(), "P1", false);

		Assertions.assertEquals(List.of("administrative_part_of", "ecclesiastical_part_of"), result.kinds());

		final List<PlaceHistory.Era> eras = result.eras().get("administrative_part_of");
		//before 1815: none; 1815-1866: Treviso and Veneto; 1867-1899: Pordenone, that is not yet part of Veneto; from 1900: both
		Assertions.assertEquals(4, eras.size());
		Assertions.assertEquals(List.of(), ids(eras.get(0)));
		Assertions.assertEquals(List.of("P3", "P5"), ids(eras.get(1)));
		Assertions.assertEquals(List.of("P4"), ids(eras.get(2)));
		Assertions.assertEquals(List.of("P4", "P5"), ids(eras.get(3)));
		Assertions.assertEquals("P3", eras.get(1).nearest().getId());
		Assertions.assertNull(eras.get(0).nearest());
		//the dates are the ones written
		Assertions.assertEquals("1815-01-01", eras.get(1).from());
		Assertions.assertEquals("1866-12-31", eras.get(1).to());
		Assertions.assertEquals("", eras.get(0).from());
		Assertions.assertEquals("", eras.get(3).to());
	}

	@Test
	void aKindWithNoDateIsOneEraForever(){
		final List<PlaceHistory.Era> eras = PlaceHistory.build(model(), "P1", false).eras().get("ecclesiastical_part_of");

		Assertions.assertEquals(1, eras.size());
		Assertions.assertEquals(List.of("P7"), ids(eras.getFirst()));
		Assertions.assertEquals("", eras.getFirst().from());
		Assertions.assertEquals("", eras.getFirst().to());
	}

	@Test
	void aPlaceWithNoContainerHasNoEras(){
		final PlaceHistory.Result result = PlaceHistory.build(model(), "P5", false);

		Assertions.assertTrue(result.kinds().isEmpty());
		Assertions.assertTrue(result.eras().isEmpty());
		//Veneto holds nothing itself, but Sacile is inside it, through Treviso, and Cavolano through Sacile
		Assertions.assertTrue(PlaceHistory.build(model(), "P5", true).insidePlaces() >= 4);
		Assertions.assertTrue(ids(PlaceHistory.build(model(), "P5", true)).contains("E1"));
	}

	@Test
	void thereIsNothingForAnUnknownPlace(){
		Assertions.assertTrue(PlaceHistory.build(model(), "missing", true).isEmpty());
		Assertions.assertTrue(PlaceHistory.build(model(), null, true).isEmpty());
		//an individual is not a place
		Assertions.assertTrue(PlaceHistory.build(model(), "I1", true).isEmpty());
	}

}
