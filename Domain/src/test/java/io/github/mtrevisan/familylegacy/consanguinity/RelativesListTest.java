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
package io.github.mtrevisan.familylegacy.consanguinity;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;


/** The relatives of a person up to a number of generations: who is listed, with which degree. */
class RelativesListTest{

	private static void person(final FLEFModel model, final String id){
		model.addRecord(FLEFRecord.createMainRecord(id, IndividualReader.TYPE));
	}

	private static void child(final FLEFModel model, final String childId, final String parentId){
		model.addRecord(FLEFRecord.createMainRecord("R" + childId + parentId, RelationshipReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(RelationshipReader.TAG_SUBJECT)
				.addChild(FLEFRecord.createChildWithTagAndValue(RelationshipReader.TAG_INDIVIDUAL, childId)))
			.addChild(FLEFRecord.createChildWithTag(RelationshipReader.TAG_TARGET)
				.addChild(FLEFRecord.createChildWithTagAndValue(RelationshipReader.TAG_INDIVIDUAL, parentId)))
			.addChild(FLEFRecord.createChildWithTagAndValue(RelationshipReader.TAG_TYPE, RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD)));
	}

	/** GP has F and U; F has R (the individual) and S; U has C; R has K. */
	private static FLEFModel family(){
		final FLEFModel model = new FLEFModel();
		for(final String id : new String[]{"GP", "F", "U", "R", "S", "C", "K", "X"})
			person(model, id);
		child(model, "F", "GP");
		child(model, "U", "GP");
		child(model, "R", "F");
		child(model, "S", "F");
		child(model, "C", "U");
		child(model, "K", "R");
		return model;
	}

	private static List<String> ids(final RelativesList.Result result){
		return result.rows()
			.stream()
			.map(RelativesList.Row::id)
			.toList();
	}


	@Test
	void oneGenerationListsParentsSiblingsAndChildren(){
		final RelativesList.Result result = RelativesList.of(family(), "R", 1);

		Assertions.assertEquals(List.of("F", "K", "S"), ids(result).stream().sorted().toList());
		Assertions.assertFalse(ids(result).contains("X"));
	}

	@Test
	void twoGenerationsAddGrandparentUncleAndCousin(){
		final RelativesList.Result result = RelativesList.of(family(), "R", 2);

		Assertions.assertEquals(List.of("C", "F", "GP", "K", "S", "U"), ids(result).stream().sorted().toList());
		final RelativesList.Row cousin = result.rows()
			.stream()
			.filter(row -> row.id().equals("C"))
			.findFirst()
			.orElseThrow();
		Assertions.assertEquals("GP", cousin.ancestorId());
		Assertions.assertEquals(2, cousin.generationsFromIndividual());
		Assertions.assertEquals(2, cousin.generationsFromRelative());
		Assertions.assertEquals(4, cousin.civilDegree());
		Assertions.assertEquals(2, cousin.canonicalDegree());
		Assertions.assertEquals(1, cousin.commonAncestors());
	}

	@Test
	void theNearestAreFirstAndTheIndividualIsNotListed(){
		final RelativesList.Result result = RelativesList.of(family(), "R", 2);

		Assertions.assertFalse(ids(result).contains("R"));
		Assertions.assertEquals(4, result.rows().getLast().civilDegree());
		Assertions.assertFalse(result.truncated());
	}

	@Test
	void aPersonWithNoRelativesHasAnEmptyList(){
		Assertions.assertTrue(RelativesList.of(family(), "X", 4).rows().isEmpty());
	}

	@Test
	void onlyTheNearestCommonAncestorsAreCounted(){
		final RelativesList.Result result = RelativesList.of(family(), "R", 2);

		//the child has only R as nearest common ancestor (not R's own ancestors), and the father only himself
		Assertions.assertEquals(1, row(result, "K").commonAncestors());
		Assertions.assertEquals(1, row(result, "F").commonAncestors());
		//the sibling shares the father (the mother is not in the file)
		Assertions.assertEquals(1, row(result, "S").commonAncestors());
	}

	private static RelativesList.Row row(final RelativesList.Result result, final String id){
		return result.rows()
			.stream()
			.filter(row -> row.id().equals(id))
			.findFirst()
			.orElseThrow();
	}

}
