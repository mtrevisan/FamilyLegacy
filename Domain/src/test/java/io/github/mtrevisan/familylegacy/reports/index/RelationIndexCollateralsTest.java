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
package io.github.mtrevisan.familylegacy.reports.index;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;


/** The collaterals of the ancestors: the descendants that two siblings share are walked once, and the result is the same as walking each. */
class RelationIndexCollateralsTest{

	private FLEFModel model;
	private int sequence;


	@BeforeEach
	void buildModel(){
		model = new FLEFModel();
		sequence = 0;
	}


	private void person(final String id){
		model.addRecord(FLEFRecord.createMainRecord(id, IndividualReader.TYPE));
	}

	private void childOf(final String childId, final String parentId){
		sequence ++;
		model.addRecord(FLEFRecord.createMainRecord("R" + sequence, RelationshipReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(RelationshipReader.TAG_SUBJECT)
				.addChild(FLEFRecord.createChildWithTagAndValue(RelationshipReader.TAG_INDIVIDUAL, childId)))
			.addChild(FLEFRecord.createChildWithTag(RelationshipReader.TAG_TARGET)
				.addChild(FLEFRecord.createChildWithTagAndValue(RelationshipReader.TAG_INDIVIDUAL, parentId)))
			.addChild(FLEFRecord.createChildWithTagAndValue(RelationshipReader.TAG_TYPE, RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD)));
	}

	private static List<String> ids(final List<FLEFRecord> records){
		return records.stream()
			.map(FLEFRecord::getId)
			.toList();
	}


	@Test
	void theCousinsAreTheSameAsWalkingTheDescendantsOfEachSibling(){
		//G has the children A, S1, S2 and S3; the cousin C is a child of S1 and of S2 (a pedigree that collapses), D is a child of C
		for(final String id : List.of("ROOT", "A", "G", "S1", "S2", "S3", "C", "D", "E", "F"))
			person(id);
		childOf("ROOT", "A");
		childOf("A", "G");
		childOf("S1", "G");
		childOf("S2", "G");
		childOf("S3", "G");
		childOf("C", "S1");
		childOf("C", "S2");
		childOf("D", "C");
		childOf("E", "D");
		childOf("F", "S3");
		final RelationIndex index = RelationIndex.build(model);

		final FLEFRecord root = model.getRecordById("ROOT");
		final List<FLEFRecord> direct = index.ancestorsByGeneration(root, 0);
		final List<FLEFRecord> actual = index.ancestorsWithCollaterals(root, CollateralScope.COUSINS);

		//what walking the descendants of each sibling in turn gives
		final List<FLEFRecord> expected = new ArrayList<>(direct);
		final Set<String> seen = new HashSet<>(ids(direct));
		final Set<String> directIds = new HashSet<>(seen);
		for(final FLEFRecord ancestor : direct){
			final List<FLEFRecord> parents = index.parentsOf(ancestor);
			if(parents.isEmpty())
				continue;
			for(final FLEFRecord sibling : index.childrenOf(parents.getFirst()))
				if(seen.add(sibling.getId()))
					expected.add(sibling);
		}
		final int snap = expected.size();
		for(int i = 0; i < snap; i ++){
			final FLEFRecord record = expected.get(i);
			if(directIds.contains(record.getId()))
				continue;
			for(final FLEFRecord descendant : index.descendantsByGeneration(record))
				if(seen.add(descendant.getId()))
					expected.add(descendant);
		}

		Assertions.assertEquals(ids(expected), ids(actual));
		Assertions.assertTrue(ids(actual).containsAll(List.of("C", "D", "E", "F")));
	}

}
