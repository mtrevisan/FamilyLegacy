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
package io.github.mtrevisan.familylegacy.dossier;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.GroupReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NameReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;


/** The relationships of the dossier: the other person is a link, and the brothers and sisters are listed. */
class DossierRelationshipLinksTest{

	private static FLEFRecord person(final String id, final String given){
		return FLEFRecord.createMainRecord(id, IndividualReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(IndividualReader.TAG_NAME)
				.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART)
					.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_TYPE, NameReader.ENUM_PART_TYPE_GIVEN))
					.addChild(FLEFRecord.createChildWithTagAndValue("value", given))));
	}

	private static FLEFRecord relationship(final String id, final String subject, final String subjectTag, final String target,
			final String targetTag, final String type){
		return FLEFRecord.createMainRecord(id, RelationshipReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(RelationshipReader.TAG_SUBJECT)
				.addChild(FLEFRecord.createChildWithTagAndValue(subjectTag, subject)))
			.addChild(FLEFRecord.createChildWithTag(RelationshipReader.TAG_TARGET)
				.addChild(FLEFRecord.createChildWithTagAndValue(targetTag, target)))
			.addChild(FLEFRecord.createChildWithTagAndValue(RelationshipReader.TAG_TYPE, type));
	}

	private static FLEFRecord child(final String id, final String child, final String parent, final String type){
		return relationship(id, child, RelationshipReader.TAG_INDIVIDUAL, parent, RelationshipReader.TAG_INDIVIDUAL, type);
	}

	/**
	 * Carla (I1) is the child of Antonio (I2) and Maria (I3); Bruno (I4) is the child of both; Dario (I5) is the child of Antonio and of
	 * Elena (I6); Fausto (I7) is Antonio's stepson; Giulia (I8) is Carla's wife; Carla is a member of the group G1.
	 */
	private static IndividualDossier dossierOfCarla(){
		final FLEFModel model = new FLEFModel();
		final String bio = RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD;
		model.addRecord(person("I1", "Carla"));
		model.addRecord(person("I2", "Antonio"));
		model.addRecord(person("I3", "Maria"));
		model.addRecord(person("I4", "Bruno"));
		model.addRecord(person("I5", "Dario"));
		model.addRecord(person("I6", "Elena"));
		model.addRecord(person("I7", "Fausto"));
		model.addRecord(person("I8", "Giulia"));
		model.addRecord(FLEFRecord.createMainRecord("G1", GroupReader.TYPE));
		model.addRecord(child("R1", "I1", "I2", bio));
		model.addRecord(child("R2", "I1", "I3", bio));
		model.addRecord(child("R3", "I4", "I2", bio));
		model.addRecord(child("R4", "I4", "I3", bio));
		model.addRecord(child("R5", "I5", "I2", bio));
		model.addRecord(child("R6", "I5", "I6", bio));
		model.addRecord(child("R7", "I7", "I2", RelationshipReader.ENUM_TYPE_STEP_CHILD));
		model.addRecord(relationship("R8", "I1", RelationshipReader.TAG_INDIVIDUAL, "I8", RelationshipReader.TAG_INDIVIDUAL,
			RelationshipReader.ENUM_TYPE_SPOUSE));
		model.addRecord(relationship("R9", "I1", RelationshipReader.TAG_INDIVIDUAL, "G1", RelationshipReader.TAG_GROUP,
			RelationshipReader.ENUM_TYPE_GROUP_MEMBER));
		return new IndividualDossierService(model).build("I1");
	}


	@Test
	void theOtherPersonOfARelationshipIsALink(){
		final List<DossierEntry> entries = dossierOfCarla().entriesOf(DossierSectionType.RELATIONSHIPS);

		final List<String> links = entries.stream()
			.filter(DossierEntry::hasLink)
			.map(DossierEntry::linkId)
			.toList();
		Assertions.assertTrue(links.containsAll(List.of("I2", "I3", "I8")), links.toString());
		//(the group is not a root of the individual views: no link; the row still opens its editor)
		final DossierEntry group = entries.stream()
			.filter(entry -> "R9".equals(entry.editRecord().getId()))
			.findFirst()
			.orElseThrow();
		Assertions.assertFalse(group.hasLink());
	}

	@Test
	void aLinkedRowStillOpensTheEditor(){
		final DossierEntry spouse = dossierOfCarla().entriesOf(DossierSectionType.RELATIONSHIPS).stream()
			.filter(entry -> "I8".equals(entry.linkId()))
			.findFirst()
			.orElseThrow();

		Assertions.assertEquals("R8", spouse.editRecord().getId());
		Assertions.assertTrue(spouse.value().startsWith("Giulia"), spouse.value());
	}

	@Test
	void theSiblingsAreListedOnceEachAndLinked(){
		final List<DossierEntry> siblings = dossierOfCarla().entriesOf(DossierSectionType.RELATIONSHIPS).stream()
			.filter(entry -> entry.editRecord() == null)
			.toList();

		//Bruno has both parents, Dario only one of them and another one: a half-sibling; the stepson is not a sibling
		Assertions.assertEquals(List.of("I4", "I5"), siblings.stream().map(DossierEntry::linkId).toList());
		Assertions.assertTrue(siblings.get(0).value().startsWith("Bruno") && siblings.get(1).value().startsWith("Dario"), siblings.toString());
		Assertions.assertNotEquals(siblings.get(0).label(), siblings.get(1).label());
	}

	@Test
	void anIndividualWithoutParentsHasNoSiblings(){
		final FLEFModel model = new FLEFModel();
		model.addRecord(person("I1", "Carla"));
		model.addRecord(person("I2", "Bruno"));

		Assertions.assertTrue(new IndividualDossierService(model).build("I1").entriesOf(DossierSectionType.RELATIONSHIPS).isEmpty());
	}

}
