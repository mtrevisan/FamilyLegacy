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
package io.github.mtrevisan.familylegacy.tree.chart;

import io.github.mtrevisan.familylegacy.colors.ColorPalette;
import io.github.mtrevisan.familylegacy.colors.ColorRole;
import io.github.mtrevisan.familylegacy.colors.ColorTheme;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.temporal.TemporalSvgWriter;
import io.github.mtrevisan.familylegacy.tree.GenealogyRepository;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import io.github.mtrevisan.familylegacy.StaticStateExtension;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;


@ExtendWith(StaticStateExtension.class)
class FamilyChartBuilderTest{

	private static String person(final String id, final String sex){
		return "individual " + id + " {\n\tname {\n\t\tpart {\n\t\t\ttype given\n\t\t\tvalue N" + id + "\n\t\t}\n\t}\n\tsex " + sex + "\n}\n";
	}

	private static String child(final String id, final String child, final String parent){
		return "relationship " + id + " {\n\tsubject.individual " + child + "\n\ttarget.individual " + parent
			+ "\n\ttype biological_child\n}\n";
	}

	private static String spouse(final String id, final String a, final String b){
		return "relationship " + id + " {\n\tsubject.individual " + a + "\n\ttarget.individual " + b + "\n\ttype spouse\n}\n";
	}

	/**
	 * I1 (root, male) and I2 (female) are a couple with children I3 and I4; I1 has the parents I5 (male) and I6 (female), and a sister I7;
	 * I5 has the parents I8 and I9 and a brother I10, who has a child I11; I4 is married to I12, whose parent is I13.
	 */
	private static final String FLEF = """
		header {
			protocol {
				name Family LEgacy Format
				version 0.2.0
			}
			date 2026-01-01T00:00:00Z
		}
		""" + person("I1", "male") + person("I2", "female") + person("I3", "female") + person("I4", "male") + person("I5", "male")
		+ person("I6", "female") + person("I7", "female") + person("I8", "male") + person("I9", "female") + person("I10", "male")
		+ person("I11", "female") + person("I12", "female") + person("I13", "male")
		+ spouse("S1", "I1", "I2") + spouse("S2", "I5", "I6") + spouse("S3", "I4", "I12")
		+ child("C1", "I3", "I1") + child("C2", "I3", "I2") + child("C3", "I4", "I1") + child("C4", "I4", "I2")
		+ child("C5", "I1", "I5") + child("C6", "I1", "I6") + child("C7", "I7", "I5") + child("C8", "I7", "I6")
		+ child("C9", "I5", "I8") + child("C10", "I5", "I9") + child("C11", "I10", "I8") + child("C12", "I10", "I9")
		+ child("C13", "I11", "I10") + child("C14", "I12", "I13");


	private static FamilyChart chart(final int ancestors, final int descendants, final ChartOptions.Collaterals collaterals,
			final boolean partners, final boolean inLaws){
		final FLEFModel model = new FLEFParser().parse(FLEF);
		final GenealogyRepository repository = new GenealogyRepository(RelationshipReader.BIOLOGICAL, model);
		return FamilyChartBuilder.build(repository, new ChartOptions("I1", ancestors, descendants, collaterals, partners, inLaws));
	}

	private static Set<String> ids(final FamilyChart chart){
		return chart.persons().stream().map(FamilyChart.Person::id).collect(Collectors.toSet());
	}

	@Test
	void theDirectLineIsTheAncestorsAndTheDescendants(){
		final FamilyChart chart = chart(2, 1, ChartOptions.Collaterals.NONE, false, false);

		Assertions.assertEquals(Set.of("I1", "I3", "I4", "I5", "I6", "I8", "I9"), ids(chart));
	}

	@Test
	void theGenerationsAreTheLimit(){
		Assertions.assertEquals(Set.of("I1"), ids(chart(0, 0, ChartOptions.Collaterals.NONE, false, false)));
		Assertions.assertEquals(Set.of("I1", "I5", "I6"), ids(chart(1, 0, ChartOptions.Collaterals.NONE, false, false)));
	}

	@Test
	void theCollateralsAreChosen(){
		Assertions.assertEquals(Set.of("I1", "I5", "I6", "I7", "I8", "I9", "I10", "I3", "I4"),
			ids(chart(2, 1, ChartOptions.Collaterals.SIBLINGS, false, false)));
		//(the cousin I11 is on the row of the person, so the generations of the descendants do not cut it)
		Assertions.assertEquals(Set.of("I1", "I5", "I6", "I7", "I8", "I9", "I10", "I11", "I3", "I4"),
			ids(chart(2, 1, ChartOptions.Collaterals.COUSINS, false, false)));
	}

	@Test
	void thePartnersAndTheirParentsAreChosen(){
		final Set<String> partners = ids(chart(1, 1, ChartOptions.Collaterals.NONE, true, false));
		Assertions.assertTrue(partners.containsAll(Set.of("I2", "I12")));
		Assertions.assertFalse(partners.contains("I13"));
		Assertions.assertTrue(ids(chart(1, 1, ChartOptions.Collaterals.NONE, true, true)).contains("I13"));
	}

	@Test
	void theGenerationsAreRowsAndNothingOverlaps(){
		final FamilyChart chart = chart(2, 2, ChartOptions.Collaterals.COUSINS, true, true);

		final FamilyChart.Person root = chart.persons().stream().filter(FamilyChart.Person::root).findFirst().orElseThrow();
		Assertions.assertEquals(0, root.generation());
		for(final FamilyChart.Person a : chart.persons())
			for(final FamilyChart.Person b : chart.persons())
				if(a != b && a.generation() == b.generation())
					Assertions.assertTrue(a.x() + a.width() <= b.x() || b.x() + b.width() <= a.x(), a.id() + " overlaps " + b.id());
		for(final FamilyChart.Person person : chart.persons()){
			Assertions.assertTrue(person.x() >= 0 && person.x() + person.width() <= chart.width(), person.id() + " is out of the page");
			Assertions.assertTrue(person.y() + person.height() <= chart.height());
		}
	}

	@Test
	void theParentsAreAboveTheirChildren(){
		final FamilyChart chart = chart(2, 1, ChartOptions.Collaterals.NONE, true, false);

		for(final FamilyChart.Union union : chart.unions())
			for(final String child : union.children())
				for(final String parent : union.partners())
					Assertions.assertTrue(chart.persons().stream().filter(p -> p.id().equals(parent)).findFirst().orElseThrow().y()
						< chart.persons().stream().filter(p -> p.id().equals(child)).findFirst().orElseThrow().y());
	}

	@Test
	void theChartIsDrawnAsAnSvgWithTheNames(){
		final String svg = TemporalSvgWriter.write(FamilyChartDrawing.of(chart(2, 1, ChartOptions.Collaterals.SIBLINGS, true, false)));

		Assertions.assertTrue(svg.contains("NI1") && svg.contains("NI13") == false && svg.contains("NI10"));
		Assertions.assertTrue(svg.startsWith("<?xml"));
	}

	@Test
	void theColoursOfTheBoxesAreTheOnesOfTheSetOfColoursInUse(){
		try{
			final FamilyChart chart = chart(2, 1, ChartOptions.Collaterals.SIBLINGS, true, false);
			ColorPalette.use(ColorTheme.STANDARD);
			final String standard = TemporalSvgWriter.write(FamilyChartDrawing.of(chart));
			ColorPalette.use(ColorTheme.RED_GREEN);
			final String redGreen = TemporalSvgWriter.write(FamilyChartDrawing.of(chart));

			Assertions.assertTrue(standard.contains(ColorPalette.hex(ColorTheme.STANDARD.rgb(ColorRole.SEX_FEMALE, false))));
			Assertions.assertFalse(standard.contains(ColorPalette.hex(ColorTheme.RED_GREEN.rgb(ColorRole.SEX_FEMALE, false))));
			Assertions.assertTrue(redGreen.contains(ColorPalette.hex(ColorTheme.RED_GREEN.rgb(ColorRole.SEX_FEMALE, false))));
			Assertions.assertFalse(redGreen.contains(ColorPalette.hex(ColorTheme.STANDARD.rgb(ColorRole.SEX_FEMALE, false))));
		}
		finally{
			ColorPalette.use(ColorTheme.STANDARD);
		}
	}

	@Test
	void aPersonWithNoNameIsDrawnWithAQuestionMark(){
		final FLEFModel model = new FLEFParser().parse(FLEF + "individual I20 {\n\tsex male\n}\n" + child("C20", "I20", "I1"));
		final FamilyChart chart = FamilyChartBuilder.build(new GenealogyRepository(RelationshipReader.BIOLOGICAL, model),
			new ChartOptions("I1", 0, 1, ChartOptions.Collaterals.NONE, false, false));

		Assertions.assertTrue(chart.persons().stream().noneMatch(p -> p.name() == null));
		Assertions.assertNotNull(TemporalSvgWriter.write(FamilyChartDrawing.of(chart)));
	}

	@Test
	void theBoxesCanHaveTheNumbersTheIdentifiersAndNoDates(){
		final FLEFModel model = new FLEFParser().parse(FLEF);
		final FamilyChart chart = FamilyChartBuilder.build(new GenealogyRepository(RelationshipReader.BIOLOGICAL, model),
			new ChartOptions("I1", 2, 0, ChartOptions.Collaterals.NONE, false, false, true, true, true));

		final Map<String, String> names = chart.persons().stream()
			.collect(Collectors.toMap(FamilyChart.Person::id, FamilyChart.Person::name));
		Assertions.assertEquals("1. NI1  [I1]", names.get("I1"));
		Assertions.assertTrue(names.get("I5").startsWith("2. "));
		Assertions.assertTrue(names.get("I6").startsWith("3. "));
		Assertions.assertTrue(names.get("I8").startsWith("4. "));
		Assertions.assertTrue(names.get("I9").startsWith("5. "));
		Assertions.assertTrue(chart.persons().stream().allMatch(p -> p.info().isEmpty() && p.height() == 30));
	}

	@Test
	void descendantsOfSeveralGenerationsAreLaidOut(){
		//(the width of a family is computed from the one of its children, recursively)
		final FamilyChart chart = chart(0, 3, ChartOptions.Collaterals.NONE, true, false);

		Assertions.assertTrue(ids(chart).containsAll(Set.of("I1", "I3", "I4")));
	}

	@Test
	void aMissingRootGivesAnEmptyChart(){
		final FLEFModel model = new FLEFParser().parse(FLEF);
		final FamilyChart chart = FamilyChartBuilder.build(new GenealogyRepository(RelationshipReader.BIOLOGICAL, model),
			new ChartOptions("I99", 2, 2, ChartOptions.Collaterals.NONE, false, false));

		Assertions.assertTrue(chart.persons().isEmpty());
	}

	private static FamilyChart selection(final Set<String> people, final boolean partners){
		final FLEFModel model = new FLEFParser().parse(FLEF);
		return FamilyChartBuilder.build(new GenealogyRepository(RelationshipReader.BIOLOGICAL, model),
			ChartOptions.of(people, partners, false, false, false));
	}

	@Test
	void aSetOfPeopleIsDrawnAsItIs(){
		//the tagged ones: a grandfather, a grandson and a stranger to them; nobody in between is added
		final FamilyChart chart = selection(Set.of("I5", "I1", "I3", "I7", "I11"), false);

		Assertions.assertEquals(Set.of("I5", "I1", "I3", "I7", "I11"), ids(chart));
		final Map<String, Integer> rows = chart.persons().stream()
			.collect(Collectors.toMap(FamilyChart.Person::id, FamilyChart.Person::generation));
		Assertions.assertTrue(rows.get("I5") < rows.get("I1"));
		Assertions.assertTrue(rows.get("I1") < rows.get("I3"));
		Assertions.assertEquals(rows.get("I1"), rows.get("I7"));
		Assertions.assertEquals(0, rows.get("I11"));
	}

	@Test
	void theBoxesOfASetDoNotOverlap(){
		final FamilyChart chart = selection(Set.of("I1", "I2", "I3", "I4", "I5", "I6", "I7", "I12"), true);

		for(final FamilyChart.Person a : chart.persons())
			for(final FamilyChart.Person b : chart.persons())
				if(a != b && a.generation() == b.generation())
					Assertions.assertTrue(a.x() + a.width() <= b.x() + 0.001 || b.x() + b.width() <= a.x() + 0.001,
						a.id() + " overlaps " + b.id());
	}

	@Test
	void thePartnersOfASetAreAddedIfAsked(){
		Assertions.assertEquals(Set.of("I1"), ids(selection(Set.of("I1"), false)));
		Assertions.assertEquals(Set.of("I1", "I2"), ids(selection(Set.of("I1"), true)));
	}

	@Test
	void anEmptySetGivesAnEmptyChart(){
		Assertions.assertTrue(selection(Set.of(), true).persons().isEmpty());
		Assertions.assertTrue(selection(Set.of("I99"), true).persons().isEmpty());
	}

	/** The pairs of lines (a parent to a child, on two next rows) that cross. */
	private static int crossings(final FamilyChart chart){
		final Map<String, FamilyChart.Person> byId = chart.persons().stream()
			.collect(Collectors.toMap(FamilyChart.Person::id, p -> p));
		final List<double[]> edges = new ArrayList<>();
		for(final FamilyChart.Union union : chart.unions()){
			final double from = union.partners().stream().mapToDouble(id -> byId.get(id).centerX()).average().orElse(0.);
			final int row = byId.get(union.partners().getFirst()).generation();
			for(final String child : union.children())
				if(byId.get(child).generation() == row + 1)
					edges.add(new double[]{row, from, byId.get(child).centerX()});
		}
		int count = 0;
		for(int a = 0; a < edges.size(); a ++)
			for(int b = a + 1; b < edges.size(); b ++)
				if(edges.get(a)[0] == edges.get(b)[0] && (edges.get(a)[1] - edges.get(b)[1]) * (edges.get(a)[2] - edges.get(b)[2]) < -0.001)
					count ++;
		return count;
	}

	@Test
	void theLinesOfTheSampleTreeDoNotCross(){
		for(final ChartOptions.Collaterals collaterals : ChartOptions.Collaterals.values())
			for(final boolean partners : new boolean[]{false, true})
				Assertions.assertEquals(0, crossings(chart(3, 3, collaterals, partners, partners)), collaterals + " " + partners);
	}

	@Test
	void theLinesOfASetDoNotCross(){
		Assertions.assertEquals(0, crossings(selection(Set.of("I1", "I2", "I3", "I4", "I5", "I6", "I7", "I8", "I9", "I10", "I11", "I12", "I13"), true)));
	}

	@Test
	void aLargeSetIsLaidOutInReasonableTimeAndWithFewCrossings(){
		//a family of 4 children for 5 generations: 1365 people, children numbered so that the natural order is not the good one
		final StringBuilder text = new StringBuilder("header {\n\tprotocol {\n\t\tname Family LEgacy Format\n\t\tversion 0.2.0\n\t}\n\tdate 2026-01-01T00:00:00Z\n}\n");
		final Set<String> all = new HashSet<>();
		int next = 1;
		java.util.List<String> level = java.util.List.of("P0");
		text.append(person("P0", "male"));
		all.add("P0");
		for(int depth = 0; depth < 5; depth ++){
			final List<String> following = new ArrayList<>();
			for(final String parent : level)
				for(int k = 0; k < 4; k ++){
					final String id = "P" + (next ++);
					text.append(person(id, k % 2 == 0? "male": "female")).append(child("R" + id, id, parent));
					all.add(id);
					following.add(id);
				}
			java.util.Collections.reverse(following);
			level = following;
		}
		final FLEFModel model = new FLEFParser().parse(text.toString());
		final long start = System.nanoTime();
		final FamilyChart chart = FamilyChartBuilder.build(new GenealogyRepository(RelationshipReader.BIOLOGICAL, model),
			ChartOptions.of(all, false, false, true, false));
		final long millis = (System.nanoTime() - start) / 1_000_000;

		Assertions.assertEquals(all.size(), chart.persons().size());
		Assertions.assertTrue(millis < 20_000, millis + " ms");
		Assertions.assertEquals(0, crossings(chart));
	}

	@Test
	void aLineFromFarGoesThroughALaneNotThroughABox(){
		//I13 is two rows above his child I12 (who is the partner of I4): the line passes in the row between, beside the boxes of it
		final FamilyChart chart = selection(Set.of("I5", "I1", "I4", "I12", "I13", "I7"), false);

		final FamilyChart.Union union = chart.unions().stream()
			.filter(u -> u.partners().contains("I13"))
			.findFirst()
			.orElseThrow();
		final List<FamilyChart.Waypoint> lanes = union.relays().get("I12");
		Assertions.assertNotNull(lanes);
		Assertions.assertEquals(1, lanes.size());
		for(final FamilyChart.Person person : chart.persons())
			if(Math.abs(person.y() - lanes.getFirst().y()) < 1.)
				Assertions.assertFalse(lanes.getFirst().x() > person.x() && lanes.getFirst().x() < person.x() + person.width(), person.id());
		//and it is drawn
		Assertions.assertFalse(TemporalSvgWriter.write(FamilyChartDrawing.of(chart)).isEmpty());
	}

	@Test
	void theLinesOfALargeRandomSetHardlyCross(){
		//many partners from other trees (their parents far above) and many children: a mess for any one-pass order
		final StringBuilder text = new StringBuilder("header {\n\tprotocol {\n\t\tname Family LEgacy Format\n\t\tversion 0.2.0\n\t}\n\tdate 2026-01-01T00:00:00Z\n}\n");
		final Set<String> all = new HashSet<>();
		final Random random = new Random(3);
		final List<String> people = new ArrayList<>();
		for(int i = 0; i < 60; i ++){
			final String id = "Q" + i;
			text.append(person(id, i % 2 == 0? "male": "female"));
			all.add(id);
			if(i >= 6){
				text.append(child("A" + i, id, "Q" + random.nextInt(Math.max(1, i - 1))));
				if(random.nextBoolean())
					text.append(child("B" + i, id, "Q" + random.nextInt(Math.max(1, i - 1))));
			}
			people.add(id);
		}
		final FLEFModel model = new FLEFParser().parse(text.toString());

		final FamilyChart chart = FamilyChartBuilder.build(new GenealogyRepository(RelationshipReader.BIOLOGICAL, model),
			ChartOptions.of(all, false, false, true, false));

		Assertions.assertEquals(all.size(), chart.persons().size());
		//(the search found none the day it was written; the room is for the seed)
		Assertions.assertTrue(crossings(chart) < 5, "crossings " + crossings(chart));
	}

	@Test
	void theLanesOfALineFromFarAreOnTheVerticalOfTheChildIfTheRowsAllowIt(){
		//the only people of the middle row are far from the child: the lane can be exactly over him
		final FamilyChart chart = selection(Set.of("I5", "I1", "I4", "I12", "I13", "I7", "I8", "I9", "I10", "I11"), false);

		final FamilyChart.Person child = chart.persons().stream()
			.filter(p -> p.id().equals("I12"))
			.findFirst()
			.orElseThrow();
		final FamilyChart.Union union = chart.unions().stream()
			.filter(u -> u.relays().containsKey("I12"))
			.findFirst()
			.orElseThrow();
		for(final FamilyChart.Waypoint lane : union.relays().get("I12")){
			//either on the vertical of the child or against a box of its row (no box covers the lane)
			final boolean straight = Math.abs(lane.x() - child.centerX()) < 0.5;
			final boolean blocked = chart.persons().stream()
				.anyMatch(p -> Math.abs(p.y() - lane.y()) < 1. && Math.abs(Math.abs(lane.x() - (p.x() + p.width() / 2.)) - (p.width() / 2. + 6. + 30.)) < 0.5);
			Assertions.assertTrue(straight || blocked, "lane at " + lane.x() + " child at " + child.centerX());
		}
	}

}
