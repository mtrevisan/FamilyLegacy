package io.github.mtrevisan.familylegacy.exporter;

import io.github.mtrevisan.familylegacy.golden.GoldenProject;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.search.query.QueryEvaluator;
import io.github.mtrevisan.familylegacy.search.query.QueryNode;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;


/** A saved search is an export scope: only its members are written, as for a tag, and the group is computed when the export is prepared. */
class ExportPreparerGroupTest{

	private static final QueryNode BORN_BEFORE_1800 = new QueryNode.EventDate("birth", null, 1799, QueryNode.DateMatch.WITHIN);


	@Test
	void onlyTheMembersOfTheGroupAreWritten(){
		final FLEFModel model = GoldenProject.model();
		final Set<String> members = ids(QueryEvaluator.evaluate(model, BORN_BEFORE_1800));
		Assertions.assertFalse(members.isEmpty());
		Assertions.assertTrue(members.size() < model.getRecordsByType(IndividualReader.TYPE).size(), "the group is a proper subset");

		final FLEFModel prepared = ExportPreparer.prepare(model, options(BORN_BEFORE_1800)).model();

		Assertions.assertEquals(members, ids(prepared.getRecordsByType(IndividualReader.TYPE)));
	}

	@Test
	void theGroupIsTheSameSetAsATagOnTheSameIndividuals(){
		final FLEFModel model = GoldenProject.model();
		final List<FLEFRecord> members = QueryEvaluator.evaluate(model, BORN_BEFORE_1800);
		members.forEach(member -> model.tags().add(member.getId(), "early"));

		final FLEFModel byGroup = ExportPreparer.prepare(model, options(BORN_BEFORE_1800)).model();
		final FLEFModel byTag = ExportPreparer.prepare(model,
			new ExportOptions(ExportScope.TAGGED, null, "early", null, null, true, SourceLevel.FULL)).model();

		Assertions.assertEquals(ids(byTag.getRecordsByType(IndividualReader.TYPE)), ids(byGroup.getRecordsByType(IndividualReader.TYPE)));
		Assertions.assertEquals(byTag.getRecordsByType("EVENT").size(), byGroup.getRecordsByType("EVENT").size());
	}

	@Test
	void aGroupWithoutQueryOrWithoutMembersWritesNoIndividual(){
		final FLEFModel model = GoldenProject.model();
		final QueryNode nobody = new QueryNode.Name("zzzz-nobody-has-this-name");

		Assertions.assertTrue(ExportPreparer.prepare(model, options(null)).model().getRecordsByType(IndividualReader.TYPE).isEmpty());
		Assertions.assertTrue(ExportPreparer.prepare(model, options(nobody)).model().getRecordsByType(IndividualReader.TYPE).isEmpty());
	}


	private static ExportOptions options(final QueryNode group){
		return new ExportOptions(ExportScope.GROUP, null, null, group, null, true, SourceLevel.FULL);
	}

	private static Set<String> ids(final List<FLEFRecord> records){
		final Set<String> ids = new TreeSet<>();
		records.forEach(record -> ids.add(record.getId()));
		return ids;
	}

}
