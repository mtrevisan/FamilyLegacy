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
package io.github.mtrevisan.familylegacy.tree;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;


/** Two parents of the same child are a couple in the tree, unless they are siblings. */
class TreeServiceSiblingParentsTest{

	private static final String[] CHILD_TYPES = {RelationshipReader.ENUM_TYPE_CHILD, RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD,
		RelationshipReader.ENUM_TYPE_ADOPTIVE_CHILD};


	private static FLEFModel model(final boolean siblings){
		final FLEFModel model = new FLEFModel();
		for(final String id : new String[]{"A", "B", "C", "D", "P", "Q"})
			model.addRecord(FLEFRecord.createMainRecord(id, IndividualReader.TYPE));
		//C is the biological child of B and the adoptive child of A
		model.addRecord(relationship("R1", RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD, "C", "B"));
		model.addRecord(relationship("R2", RelationshipReader.ENUM_TYPE_ADOPTIVE_CHILD, "C", "A"));
		if(siblings){
			model.addRecord(relationship("R3", RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD, "A", "P"));
			model.addRecord(relationship("R4", RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD, "B", "P"));
		}
		return model;
	}

	private static TreeNode tree(final FLEFModel model, final String individualId){
		return new TreeService(new GenealogyRepository(CHILD_TYPES, model), model).buildTree(individualId, null, true, 0);
	}


	@Test
	void siblingsWhoShareAChildAreNotACouple(){
		final TreeNode node = tree(model(true), "A");

		Assertions.assertNull(node.getPartnerId());
	}

	@Test
	void aPartnerWithoutChildrenIsInTheTree(){
		final FLEFModel model = new FLEFModel();
		for(final String id : new String[]{"A", "B"})
			model.addRecord(FLEFRecord.createMainRecord(id, IndividualReader.TYPE));
		model.addRecord(relationship("R1", RelationshipReader.ENUM_TYPE_SPOUSE, "A", "B"));

		Assertions.assertEquals("B", tree(model, "A").getPartnerId());
		Assertions.assertEquals("A", tree(model, "B").getPartnerId());
	}

	@Test
	void aPartnerAddedToAParentOfASingleParentChildIsInTheTree(){
		final FLEFModel model = new FLEFModel();
		for(final String id : new String[]{"A", "B", "C"})
			model.addRecord(FLEFRecord.createMainRecord(id, IndividualReader.TYPE));
		model.addRecord(relationship("R1", RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD, "C", "A"));
		model.addRecord(relationship("R2", RelationshipReader.ENUM_TYPE_SPOUSE, "A", "B"));

		final TreeNode node = tree(model, "A");

		Assertions.assertEquals("B", node.getPartnerId());
		Assertions.assertNotNull(node.getBiologicalChildrenData());
	}

	@Test
	void unrelatedParentsOfTheSameChildAreACouple(){
		final TreeNode node = tree(model(false), "A");

		Assertions.assertEquals("B", node.getPartnerId());
	}


	@Test
	void onlyTheBiologicalParentIsInTheTreeWhenThereIsOne(){
		final FLEFModel model = model(false);
		final TreeNode node = new TreeService(new GenealogyRepository(CHILD_TYPES, model), model).buildTree("C", null, false, 1);

		Assertions.assertEquals("B", node.getFather().getIndividualId());
		Assertions.assertNull(node.getMother());
	}

	@Test
	void aSetOfParentsForEachAdoptionAndTheOneByBirthFirst(){
		final FLEFModel model = model(false);
		final GenealogyRepository repository = new GenealogyRepository(CHILD_TYPES, model);
		final List<GenealogyRepository.ParentSet> sets = repository.getParentSets("C");

		Assertions.assertEquals(2, sets.size());
		Assertions.assertTrue(sets.get(0).biological());
		Assertions.assertEquals("B", sets.get(0).parents().getFirst().getId());
		Assertions.assertFalse(sets.get(1).biological());
		Assertions.assertEquals("A", sets.get(1).parents().getFirst().getId());
	}

	@Test
	void adoptiveParentsWhoArePartnersAreOneSet(){
		final FLEFModel model = model(false);
		model.addRecord(relationship("R11", RelationshipReader.ENUM_TYPE_ADOPTIVE_CHILD, "D", "A"));
		model.addRecord(relationship("R12", RelationshipReader.ENUM_TYPE_ADOPTIVE_CHILD, "D", "B"));
		model.addRecord(relationship("R13", RelationshipReader.ENUM_TYPE_SPOUSE, "A", "B"));
		final GenealogyRepository repository = new GenealogyRepository(CHILD_TYPES, model);

		Assertions.assertEquals(1, repository.getParentSets("D").size());
		Assertions.assertEquals(2, repository.getParentSets("D").getFirst().parents().size());
	}

	@Test
	void aStepParentComesWithThePartnerWhoIsAParentToo(){
		final FLEFModel model = model(false);
		//A is the step-parent of D, B is the biological father of D and the partner of A
		model.addRecord(relationship("R14", RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD, "D", "B"));
		model.addRecord(relationship("R15", RelationshipReader.ENUM_TYPE_STEP_CHILD, "D", "A"));
		model.addRecord(relationship("R16", RelationshipReader.ENUM_TYPE_SPOUSE, "A", "B"));
		final GenealogyRepository repository = new GenealogyRepository(new String[]{RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD,
			RelationshipReader.ENUM_TYPE_STEP_CHILD}, model);
		final List<GenealogyRepository.ParentSet> sets = repository.getParentSets("D");

		Assertions.assertEquals(2, sets.size());
		Assertions.assertEquals(1, sets.get(0).parents().size());
		Assertions.assertEquals(2, sets.get(1).parents().size());
	}

	@Test
	void cyclingShowsTheNextSetAndTellsTheListeners(){
		final FLEFModel model = model(false);
		final GenealogyRepository repository = new GenealogyRepository(CHILD_TYPES, model);
		final TreeService service = new TreeService(repository, model);
		final int[] told = new int[1];
		repository.addParentSetListener(() -> told[0] ++);

		Assertions.assertEquals("B", service.buildTree("C", null, false, 1).getFather().getIndividualId());

		repository.cycleParentSet("C");
		final TreeNode adoptive = service.buildTree("C", null, false, 1);
		Assertions.assertEquals("A", adoptive.getFather().getIndividualId());
		Assertions.assertTrue(adoptive.isFatherNonBiological());

		repository.cycleParentSet("C");
		Assertions.assertEquals("B", service.buildTree("C", null, false, 1).getFather().getIndividualId());
		Assertions.assertEquals(2, told[0]);
	}

	@Test
	void biologicalParentsAreBothInTheTree(){
		final FLEFModel model = model(false);
		model.addRecord(relationship("R9", RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD, "D", "A"));
		model.addRecord(relationship("R10", RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD, "D", "B"));
		final TreeNode node = new TreeService(new GenealogyRepository(CHILD_TYPES, model), model).buildTree("D", null, false, 1);

		Assertions.assertNotNull(node.getMother());
	}

	@Test
	void theLinkOfAChildToEachParentOfTheCoupleIsKept(){
		final FLEFModel model = model(false);
		final TreeService service = new TreeService(new GenealogyRepository(CHILD_TYPES, model), model);
		final SiblingsData children = service.buildChildrenData("A").values().iterator().next();

		Assertions.assertEquals(RelationshipReader.ENUM_TYPE_ADOPTIVE_CHILD, children.getRelationshipType("C", "A"));
		Assertions.assertEquals(RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD, children.getRelationshipType("C", "B"));
	}


	private static FLEFRecord relationship(final String id, final String type, final String subject, final String target){
		return FLEFRecord.createMainRecord(id, RelationshipReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(RelationshipReader.TAG_TYPE, type))
			.addChild(FLEFRecord.createChildWithTag(RelationshipReader.TAG_SUBJECT)
				.addChild(FLEFRecord.createChildWithTagAndValue(IndividualReader.TYPE, subject)))
			.addChild(FLEFRecord.createChildWithTag(RelationshipReader.TAG_TARGET)
				.addChild(FLEFRecord.createChildWithTagAndValue(IndividualReader.TYPE, target)));
	}

}
