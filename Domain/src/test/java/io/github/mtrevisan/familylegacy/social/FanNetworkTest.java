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
package io.github.mtrevisan.familylegacy.social;

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.grammar.FLEFGrammarParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;


/** The graph of the FAN network, and "why are these two individuals connected?". */
class FanNetworkTest{

	private static final String AUDIT = "\taudit.creation.date 2026-01-01T00:00:00Z\n";
	private static final String HEADER = """
		header {
			protocol {
				name Family LEgacy Format
				version 0.2.0
			}
			date 2026-01-01T00:00:00Z
		}
		""";


	@BeforeAll
	static void loadGrammar() throws IOException{
		try(final InputStream is = FanNetworkTest.class.getResourceAsStream("/gedg/flef_0.2.0.gedg")){
			FLEFGrammarParser.parse(new String(is.readAllBytes(), StandardCharsets.UTF_8));
		}
	}


	/** An individual with a death event, so that it is not living and is public. */
	private static String individual(final String id){
		return "individual " + id + " {\n" + AUDIT + "}\n"
			+ "event D" + id + " {\n\ttype death\n" + AUDIT + "}\n"
			+ participation("DP" + id, "D" + id, id, "principal");
	}

	private static String event(final String id, final String year, final String placeId){
		return "event " + id + " {\n\ttype death\n\tdate.value.point {\n\t\tvalue.full_date " + year + "\n\t\tcalendar gregorian\n\t}\n"
			+ (placeId != null? "\tplace.place " + placeId + "\n": "") + AUDIT + "}\n";
	}

	private static String place(final String id, final String name){
		return "place " + id + " {\n\tname.value " + name + "\n\ttype city\n" + AUDIT + "}\n";
	}

	private static String participation(final String id, final String eventId, final String individualId, final String role){
		return "event_participation " + id + " {\n\tevent " + eventId + "\n\tparticipant.individual " + individualId + "\n\trole " + role
			+ "\n" + AUDIT + "}\n";
	}

	private static String relationship(final String id, final String subjectId, final String targetId, final String type){
		return "relationship " + id + " {\n\tsubject.individual " + subjectId + "\n\ttarget.individual " + targetId
			+ "\n\ttype " + type + "\n" + AUDIT + "}\n";
	}

	private static String group(final String id){
		return "group " + id + " {\n\tname Guild\n" + AUDIT + "}\n";
	}

	private static String member(final String id, final String individualId, final String groupId){
		return "relationship " + id + " {\n\tsubject.individual " + individualId + "\n\ttarget.group " + groupId
			+ "\n\ttype group_member\n" + AUDIT + "}\n";
	}

	private static FLEFModel model(final String... records){
		return new FLEFParser().parse(HEADER + String.join("", records));
	}


	@Test
	void theGraphHasTheSubjectInTheMiddleAndALinkForEachPairAtTheSameEvent(){
		//I2 and I3 are both witnesses at E1 (they are linked); I4 only at E2
		final FLEFModel model = model(individual("I1"), individual("I2"), individual("I3"), individual("I4"),
			event("E1", "1890", null), event("E2", "1900", null),
			participation("EP1", "E1", "I1", "principal"), participation("EP2", "E1", "I2", "witness"),
			participation("EP3", "E1", "I3", "witness"),
			participation("EP4", "E2", "I1", "principal"), participation("EP5", "E2", "I4", "witness"));

		final FanGraph graph = new FanService(model).graph("I1", 10);

		Assertions.assertEquals("I1", graph.nodes().getFirst().personId());
		Assertions.assertEquals(List.of("I2", "I3", "I4"), graph.nodes().stream().skip(1).map(FanGraph.Node::personId).sorted().toList());
		//three links with the subject and one between the two witnesses of the same event
		Assertions.assertEquals(4, graph.edges().size());
		Assertions.assertTrue(graph.edges().stream()
			.anyMatch(edge -> edge.firstId().equals("I2") && edge.secondId().equals("I3") && edge.sharedEvents() == 1));
		Assertions.assertTrue(graph.edges().stream().noneMatch(edge -> edge.secondId().equals("I4") && !edge.firstId().equals("I1")));
	}

	@Test
	void theGraphIsLimitedToTheStrongestPeople(){
		final FLEFModel model = model(individual("I1"), individual("I2"), individual("I3"),
			event("E1", "1890", null), event("E2", "1900", null),
			participation("EP1", "E1", "I1", "principal"), participation("EP2", "E1", "I2", "witness"),
			participation("EP3", "E1", "I3", "witness"),
			participation("EP4", "E2", "I1", "principal"), participation("EP5", "E2", "I2", "witness"));

		final FanGraph graph = new FanService(model).graph("I1", 1);

		Assertions.assertEquals(List.of("I1", "I2"), graph.nodes().stream().map(FanGraph.Node::personId).toList());
		Assertions.assertEquals(1, graph.edges().size());
	}

	@Test
	void theGraphOfAnUnknownIndividualIsEmpty(){
		Assertions.assertTrue(new FanService(model(individual("I1"))).graph("X9", 10).isEmpty());
		Assertions.assertTrue(new FanService(model(individual("I1"))).graph("I1", 10).isEmpty());
	}

	@Test
	void twoIndividualsAreJoinedByEventsPlacesGroupsAndRelationships(){
		final FLEFModel model = model(individual("I1"), individual("I2"),
			place("P1", "Treviso"), event("E1", "1890", "P1"), event("E2", "1900", "P1"),
			participation("EP1", "E1", "I1", "principal"), participation("EP2", "E1", "I2", "witness"),
			//the same place at another time, with no common event
			participation("EP3", "E2", "I1", "principal"),
			relationship("R1", "I1", "I2", "civil_spouse"),
			group("G1"), member("M1", "I1", "G1"), member("M2", "I2", "G1"));

		final FanConnection connection = new FanConnectionService(model).explain("I1", "I2");

		Assertions.assertFalse(connection.isEmpty());
		Assertions.assertEquals(List.of("civil_spouse"), connection.relationshipTypes());
		Assertions.assertEquals(1, connection.events().size());
		Assertions.assertEquals("E1", connection.events().getFirst().eventId());
		Assertions.assertEquals("principal", connection.events().getFirst().firstRole());
		Assertions.assertEquals("witness", connection.events().getFirst().secondRole());
		Assertions.assertEquals(List.of("G1"), connection.groupIds());
		Assertions.assertEquals(List.of("Treviso"), connection.places());
	}

	@Test
	void theBloodKinshipIsTold(){
		final FLEFModel model = model(individual("I1"), individual("I2"), individual("I3"),
			relationship("R1", "I1", "I2", "biological_child"), relationship("R2", "I3", "I2", "biological_child"));

		final FanConnection connection = new FanConnectionService(model).explain("I1", "I3");

		Assertions.assertNotNull(connection.kinship());
		Assertions.assertFalse(connection.isEmpty());
	}

	@Test
	void twoStrangersHaveNothingInCommon(){
		final FLEFModel model = model(individual("I1"), individual("I2"));

		final FanConnection connection = new FanConnectionService(model).explain("I1", "I2");

		Assertions.assertTrue(connection.isEmpty());
		Assertions.assertNull(connection.kinship());
	}

	@Test
	void anIndividualAndItselfOrAnUnknownOneAreNotConnected(){
		final FLEFModel model = model(individual("I1"));

		Assertions.assertTrue(new FanConnectionService(model).explain("I1", "I1").isEmpty());
		Assertions.assertTrue(new FanConnectionService(model).explain("I1", "X9").isEmpty());
		Assertions.assertTrue(new FanConnectionService(model).explain(null, "I1").isEmpty());
	}

}
