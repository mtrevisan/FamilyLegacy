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
package io.github.mtrevisan.familylegacy.ego;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.GroupReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.tree.GenealogyRepository;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;


/** The ego network: who is a parent, a partner, a child, an associate or a group of the ego, and the changes that the mutator makes. */
class EgoNetworkServiceTest{

	private FLEFModel model;
	private EgoNetworkService service;
	private EgoNetworkMutator mutator;
	private final List<String> notified = new ArrayList<>();


	@BeforeEach
	void buildModel(){
		model = new FLEFModel();
		notified.clear();
		for(final String id : new String[]{"EGO", "FATHER", "MOTHER", "WIFE", "SON", "FRIEND", "OTHER"})
			model.addRecord(FLEFRecord.createMainRecord(id, IndividualReader.TYPE));
		model.addRecord(FLEFRecord.createMainRecord("G1", GroupReader.TYPE));

		final GenealogyRepository repository = new GenealogyRepository(RelationshipReader.CHILD_TYPES.toArray(String[]::new), model);
		service = new EgoNetworkService(repository, model);
		mutator = new EgoNetworkMutator(model, service, notified::add);
	}


	private void relationship(final String id, final String type, final String subjectTag, final String subject,
			final String targetTag, final String target){
		model.addRecord(FLEFRecord.createMainRecord(id, RelationshipReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(RelationshipReader.TAG_TYPE, type))
			.addChild(FLEFRecord.createChildWithTag(RelationshipReader.TAG_SUBJECT)
				.addChild(FLEFRecord.createChildWithTagAndValue(subjectTag, subject)))
			.addChild(FLEFRecord.createChildWithTag(RelationshipReader.TAG_TARGET)
				.addChild(FLEFRecord.createChildWithTagAndValue(targetTag, target))));
	}

	private void relationship(final String id, final String type, final String subject, final String target){
		relationship(id, type, IndividualReader.TYPE, subject, IndividualReader.TYPE, target);
	}

	private static Set<String> ids(final EgoNode node, final EgoNode.RelationshipCategory category){
		return node.getRelatedNodes(category).stream()
			.map(EgoNode::getEgoId)
			.collect(Collectors.toSet());
	}


	@Test
	void anUnknownOrEmptyIdGivesNoNetwork(){
		Assertions.assertNull(service.buildEgoNetwork(null));
		Assertions.assertNull(service.buildEgoNetwork(""));
		Assertions.assertNull(service.buildEgoNetwork("nobody"));
	}

	@Test
	void anIndividualWithoutRelationshipsHasAnEmptyNetwork(){
		final EgoNode ego = service.buildEgoNetwork("EGO");

		Assertions.assertEquals("EGO", ego.getEgoId());
		for(final EgoNode.RelationshipCategory category : EgoNode.RelationshipCategory.values())
			Assertions.assertTrue(ego.getRelatedNodes(category).isEmpty(), category.name());
		Assertions.assertTrue(ego.getGroupRecords().isEmpty());
	}

	@Test
	void parentsPartnersAndChildrenAreSortedByTheirRoleToTheEgo(){
		relationship("R1", RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD, "EGO", "FATHER");
		relationship("R2", RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD, "EGO", "MOTHER");
		relationship("R3", RelationshipReader.ENUM_TYPE_SPOUSE, "EGO", "WIFE");
		relationship("R4", RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD, "SON", "EGO");

		final EgoNode ego = service.buildEgoNetwork("EGO");

		Assertions.assertEquals(Set.of("FATHER", "MOTHER"), ids(ego, EgoNode.RelationshipCategory.PARENT));
		Assertions.assertEquals(Set.of("WIFE"), ids(ego, EgoNode.RelationshipCategory.PARTNER));
		Assertions.assertEquals(Set.of("SON"), ids(ego, EgoNode.RelationshipCategory.CHILD));
		Assertions.assertTrue(ids(ego, EgoNode.RelationshipCategory.ASSOCIATE).isEmpty());
	}

	@Test
	void theDirectionOfTheRelationshipIsKeptOnTheNode(){
		relationship("R1", RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD, "EGO", "FATHER");
		relationship("R4", RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD, "SON", "EGO");

		final EgoNode ego = service.buildEgoNetwork("EGO");

		final EgoNode father = ego.getRelatedNodes(EgoNode.RelationshipCategory.PARENT).iterator().next();
		final EgoNode son = ego.getRelatedNodes(EgoNode.RelationshipCategory.CHILD).iterator().next();
		Assertions.assertFalse(father.getRelationsWithEgo().get(0).isInverse());
		Assertions.assertTrue(son.getRelationsWithEgo().get(0).isInverse());
		Assertions.assertEquals(RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD, son.getRelationsWithEgo().get(0).type());
	}

	@Test
	void twoRelationshipsWithTheSamePersonAreOneNodeWithTwoRelations(){
		relationship("R1", RelationshipReader.ENUM_TYPE_SPOUSE, "EGO", "WIFE");
		relationship("R2", RelationshipReader.ENUM_TYPE_CIVIL_SPOUSE, "WIFE", "EGO");

		final EgoNode ego = service.buildEgoNetwork("EGO");

		Assertions.assertEquals(1, ego.getRelatedNodes(EgoNode.RelationshipCategory.PARTNER).size());
		final EgoNode wife = ego.getRelatedNodes(EgoNode.RelationshipCategory.PARTNER).iterator().next();
		Assertions.assertEquals(2, wife.getRelationsWithEgo().size());
		Assertions.assertFalse(wife.getRelationsWithEgo().get(0).isInverse());
		Assertions.assertTrue(wife.getRelationsWithEgo().get(1).isInverse());
	}

	@Test
	void anAssociateIsNotAParentNorAPartner(){
		relationship("R1", RelationshipReader.ENUM_TYPE_ASSOCIATE, "EGO", "FRIEND");

		final EgoNode ego = service.buildEgoNetwork("EGO");

		Assertions.assertEquals(Set.of("FRIEND"), ids(ego, EgoNode.RelationshipCategory.ASSOCIATE));
		Assertions.assertTrue(ids(ego, EgoNode.RelationshipCategory.PARENT).isEmpty());
		Assertions.assertTrue(ids(ego, EgoNode.RelationshipCategory.PARTNER).isEmpty());
	}

	@Test
	void theGroupsOfTheEgoAreRecordsNotNodes(){
		relationship("R1", RelationshipReader.ENUM_TYPE_GROUP_MEMBER, IndividualReader.TYPE, "EGO", GroupReader.TYPE, "G1");

		final EgoNode ego = service.buildEgoNetwork("EGO");

		Assertions.assertEquals(1, ego.getGroupRecords().size());
		final FLEFRecord group = ego.getGroupRecords().iterator().next();
		Assertions.assertEquals("G1", group.getId());
		Assertions.assertEquals(RelationshipReader.ENUM_TYPE_GROUP_MEMBER, ego.getGroupRelationInfo(group).get(0).type());
		Assertions.assertTrue(ids(ego, EgoNode.RelationshipCategory.GROUP).isEmpty());
	}

	@Test
	void theNetworkOfAGroupHasItsMembersAsChildren(){
		relationship("R1", RelationshipReader.ENUM_TYPE_GROUP_MEMBER, IndividualReader.TYPE, "EGO", GroupReader.TYPE, "G1");

		final EgoNode group = service.buildEgoNetwork("G1");

		Assertions.assertEquals(Set.of("EGO"), ids(group, EgoNode.RelationshipCategory.CHILD));
	}

	@Test
	void aRelationshipWithoutTypeOrWithAMissingRecordIsIgnored(){
		model.addRecord(FLEFRecord.createMainRecord("R1", RelationshipReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(RelationshipReader.TAG_SUBJECT)
				.addChild(FLEFRecord.createChildWithTagAndValue(IndividualReader.TYPE, "EGO")))
			.addChild(FLEFRecord.createChildWithTag(RelationshipReader.TAG_TARGET)
				.addChild(FLEFRecord.createChildWithTagAndValue(IndividualReader.TYPE, "FATHER"))));
		relationship("R2", RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD, "EGO", "GHOST");

		final EgoNode ego = service.buildEgoNetwork("EGO");

		Assertions.assertTrue(ids(ego, EgoNode.RelationshipCategory.PARENT).isEmpty());
	}

	@Test
	void theIndexIsKeptUntilItIsInvalidated(){
		final EgoNode before = service.buildEgoNetwork("EGO");
		Assertions.assertTrue(before.getRelatedNodes(EgoNode.RelationshipCategory.PARTNER).isEmpty());

		relationship("R1", RelationshipReader.ENUM_TYPE_SPOUSE, "EGO", "WIFE");
		Assertions.assertTrue(service.buildEgoNetwork("EGO").getRelatedNodes(EgoNode.RelationshipCategory.PARTNER).isEmpty(),
			"the relationships are indexed once");

		service.invalidateIndices();

		Assertions.assertEquals(Set.of("WIFE"), ids(service.buildEgoNetwork("EGO"), EgoNode.RelationshipCategory.PARTNER));
	}

	@Test
	void unlinkingRemovesTheRelationshipInEitherDirectionAndTellsTheTree(){
		relationship("R1", RelationshipReader.ENUM_TYPE_SPOUSE, "EGO", "WIFE");
		relationship("R2", RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD, "SON", "EGO");
		Assertions.assertEquals(1, service.buildEgoNetwork("EGO").getRelatedNodes(EgoNode.RelationshipCategory.PARTNER).size());

		//the records are given in the opposite order to the one of the relationship
		mutator.unlinkRelationship(model.getRecordById("WIFE"), model.getRecordById("EGO"), "EGO");

		Assertions.assertNull(model.getRecordById("R1"));
		Assertions.assertNotNull(model.getRecordById("R2"), "the other relationships stay");
		Assertions.assertEquals(List.of("EGO"), notified);
		final EgoNode ego = service.buildEgoNetwork("EGO");
		Assertions.assertTrue(ego.getRelatedNodes(EgoNode.RelationshipCategory.PARTNER).isEmpty());
		Assertions.assertEquals(Set.of("SON"), ids(ego, EgoNode.RelationshipCategory.CHILD));
	}

	@Test
	void unlinkingWithAMissingRecordDoesNothing(){
		relationship("R1", RelationshipReader.ENUM_TYPE_SPOUSE, "EGO", "WIFE");

		mutator.unlinkRelationship(null, model.getRecordById("EGO"), "EGO");
		mutator.unlinkRelationship(model.getRecordById("EGO"), null, "EGO");

		Assertions.assertNotNull(model.getRecordById("R1"));
		Assertions.assertTrue(notified.isEmpty());
	}

	@Test
	void navigatingGoesOnlyToARecordThatExists(){
		mutator.navigateToEgo("WIFE");
		mutator.navigateToEgo("GHOST");
		mutator.navigateToEgo("");
		mutator.navigateToEgo(null);

		Assertions.assertEquals(List.of("WIFE"), notified);
	}

}
