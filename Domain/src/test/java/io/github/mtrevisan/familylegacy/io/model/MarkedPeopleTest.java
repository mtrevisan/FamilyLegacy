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
package io.github.mtrevisan.familylegacy.io.model;

import io.github.mtrevisan.familylegacy.exporter.ExportOptions;
import io.github.mtrevisan.familylegacy.exporter.ExportPreparer;
import io.github.mtrevisan.familylegacy.exporter.ExportScope;
import io.github.mtrevisan.familylegacy.exporter.SourceLevel;
import io.github.mtrevisan.familylegacy.golden.GoldenProject;
import io.github.mtrevisan.familylegacy.individual.Branches;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;


/** The marked people: the set, the branches that can be marked, and the export that takes them. */
class MarkedPeopleTest{

	@Test
	void marksAreToggledInvertedAndCleared(){
		final MarkedPeople marks = new MarkedPeople();
		final int[] changes = {0};
		marks.addChangeListener(() -> changes[0] ++);

		marks.add(List.of("I1", "I2"));
		marks.toggle("I3");
		marks.toggle("I1");
		Assertions.assertEquals(List.of("I2", "I3"), marks.ids());

		marks.invert(List.of("I1", "I2"));
		Assertions.assertEquals(List.of("I3", "I1"), marks.ids(), "I2 is unmarked, I1 marked, I3 is outside the universe and stays");

		marks.retainOnly("I1"::equals);
		Assertions.assertEquals(List.of("I1"), marks.ids());
		marks.clear();
		Assertions.assertTrue(marks.isEmpty());
		Assertions.assertTrue(changes[0] >= 6);
	}

	@Test
	void theBranchesFollowTheRelationships(){
		final FLEFModel model = GoldenProject.model();
		final String root = "I1";

		final Set<String> descendants = Branches.descendants(model, root);
		Assertions.assertTrue(descendants.contains(root));
		Assertions.assertTrue(descendants.size() > 1, "the first of the Rossi has descendants");
		for(final String id : descendants)
			Assertions.assertTrue(Branches.ancestors(model, id).contains(root), id + " descends from " + root);

		final String child = descendants.stream().filter(id -> !id.equals(root)).findFirst().orElseThrow();
		Assertions.assertTrue(Branches.family(model, root).contains(root));
		Assertions.assertTrue(Branches.ancestors(model, child).size() > 1);
		Assertions.assertTrue(Branches.family(model, "nobody").isEmpty());
	}

	@Test
	void onlyTheMarkedPeopleAreExported(){
		final FLEFModel model = GoldenProject.model();
		model.marks().add(List.of("I1", "I2"));

		final FLEFModel prepared = ExportPreparer.prepare(model,
			new ExportOptions(ExportScope.MARKED, null, null, null, null, true, SourceLevel.FULL)).model();

		final Set<String> ids = new TreeSet<>();
		for(final FLEFRecord individual : prepared.getRecordsByType(IndividualReader.TYPE))
			ids.add(individual.getId());
		Assertions.assertEquals(Set.of("I1", "I2"), ids);
	}

	@Test
	void theMarksAreSharedWithTheReadOnlyView(){
		final FLEFModel model = GoldenProject.model();

		Assertions.assertSame(model.marks(), new ModelHistory(model).readOnlyView().marks());
	}

}
