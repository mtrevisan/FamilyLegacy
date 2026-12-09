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
package io.github.mtrevisan.familylegacy.search.query;

import io.github.mtrevisan.familylegacy.golden.GoldenProject;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;


/** The quick views: the questions "who else..." about an individual of the golden project (the Rossi family of Treviso). */
class QuickViewsTest{

	private static List<String> ids(final FLEFModel model, final QueryNode query){
		return QueryEvaluator.evaluate(model, query).stream()
			.map(FLEFRecord::getId)
			.toList();
	}


	@Test
	void theSameSurnameFindsTheFamilyAndTheIndividualItself(){
		final FLEFModel model = GoldenProject.model();
		final FLEFRecord giovanni = model.getRecordById("I1");

		final QueryNode query = QuickViews.of(model, giovanni, QuickViews.Kind.SAME_SURNAME);

		Assertions.assertEquals(new QueryNode.Name("Rossi"), query);
		final List<String> found = ids(model, query);
		Assertions.assertTrue(found.contains("I1"), "the individual holds its own question");
		Assertions.assertFalse(found.contains("I2"), "Maria is a Bianchi");
	}

	@Test
	void theSameBirthYearAsksTheYearOfTheBirth(){
		final FLEFModel model = GoldenProject.model();

		final QueryNode query = QuickViews.of(model, model.getRecordById("I1"), QuickViews.Kind.SAME_BIRTH_YEAR);

		Assertions.assertEquals(new QueryNode.EventDate("birth", 1750, 1750, QueryNode.DateMatch.WITHIN), query);
		Assertions.assertTrue(ids(model, query).contains("I1"));
	}

	@Test
	void theSameBirthPlaceAsksThePlaceOfTheBirth(){
		final FLEFModel model = GoldenProject.model();

		final QueryNode query = QuickViews.of(model, model.getRecordById("I1"), QuickViews.Kind.SAME_BIRTH_PLACE);

		Assertions.assertInstanceOf(QueryNode.EventPlace.class, query);
		Assertions.assertEquals("birth", ((QueryNode.EventPlace)query).event());
		Assertions.assertTrue(((QueryNode.EventPlace)query).place().contains("Treviso"));
		Assertions.assertTrue(ids(model, query).contains("I1"));
	}

	@Test
	void theSameSourceAsksTheSourcesTheIndividualIsCitedIn(){
		final FLEFModel model = GoldenProject.model();

		final QueryNode query = QuickViews.of(model, model.getRecordById("I1"), QuickViews.Kind.SAME_SOURCE);

		Assertions.assertEquals(new QueryNode.Cites("S1"), query);
		final List<String> found = ids(model, query);
		Assertions.assertTrue(found.contains("I1"));
		Assertions.assertEquals(QueryEvaluator.evaluate(model, new QueryNode.Has(QueryNode.Fact.SOURCE)).size(), found.size(),
			"the only source of the file is the one every cited individual cites");
	}

	@Test
	void aQuickViewIsSavedAndLoadedAsAnyOtherQuestion(){
		final QueryNode cites = new QueryNode.Group(QueryNode.Operator.OR, List.of(new QueryNode.Cites("S1"), new QueryNode.Cites("S2")));

		Assertions.assertEquals(cites, QueryJson.fromJson(QueryJson.toJson(cites)));
	}

	@Test
	void anIndividualWithNothingToAskGetsNoQuickView(){
		final FLEFModel model = GoldenProject.model();
		final FLEFRecord noBirth = model.getRecordById("I9");

		Assertions.assertNull(QuickViews.of(model, noBirth, QuickViews.Kind.SAME_BIRTH_PLACE));
		Assertions.assertNull(QuickViews.of(model, noBirth, QuickViews.Kind.SAME_BIRTH_YEAR));
		Assertions.assertNull(QuickViews.of(model, null, QuickViews.Kind.SAME_SURNAME));
	}

}
