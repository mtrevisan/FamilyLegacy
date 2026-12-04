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
package io.github.mtrevisan.familylegacy.search;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;


/** The negated terms ({@code -word}) and the option that requires every term ({@link SearchMode#ALL_TERMS}). */
class SearchQueryNegationTest{

	private static final Set<SearchMode> NONE = Set.of();
	private static final Set<SearchMode> ALL = Set.of(SearchMode.ALL_TERMS);


	private static List<String> shown(final String query){
		return SearchQuery.parse(query).terms().stream()
			.map(t -> t.kind().name().charAt(0) + ":" + t.display())
			.toList();
	}

	private static boolean passes(final String query, final String text, final Set<SearchMode> modes){
		return SearchMatcher.score(query, text, modes).passes();
	}


	@Test
	void aLeadingMinusNegatesAnyKindOfTerm(){
		Assertions.assertEquals(List.of("W:rossi", "W:-anna"), shown("rossi -anna"));
		Assertions.assertEquals(List.of("P:-\"anna maria\""), shown("-\"Anna Maria\""));
		Assertions.assertEquals(List.of("W:-an*"), shown("-an*"));
		Assertions.assertTrue(SearchQuery.parse("-anna").terms().getFirst().negated());
		Assertions.assertEquals(1, SearchQuery.parse("rossi -anna").positiveCount());
	}

	@Test
	void aMinusElsewhereIsAPlainCharacter(){
		Assertions.assertEquals(List.of("P:\"rossi-bianchi\""), shown("Rossi-Bianchi"));
		Assertions.assertEquals(List.of("P:\"-\""), shown("-"));
		Assertions.assertEquals(List.of("W:rossi", "P:\"-\""), shown("rossi -"));
		Assertions.assertFalse(SearchQuery.parse("rossi-bianchi").terms().getFirst().negated());
	}

	@Test
	void anEscapedMinusIsLiteral(){
		Assertions.assertEquals(List.of("P:\"-anna\""), shown("\\-anna"));
		Assertions.assertFalse(SearchQuery.parse("\\-anna").terms().getFirst().negated());
	}

	@Test
	void aWordBeforeAQuoteKeepsItsOwnNegation(){
		final List<SearchQuery.Term> terms = SearchQuery.parse("-ab\"cd ef\"").terms();

		Assertions.assertTrue(terms.get(0).negated());
		Assertions.assertFalse(terms.get(1).negated());
	}

	@Test
	void aNegatedTermLeavesOutTheRecordsThatHaveIt(){
		Assertions.assertTrue(passes("rossi -anna", "Mario Rossi", NONE));
		Assertions.assertFalse(passes("rossi -anna", "Anna Rossi", NONE));
		Assertions.assertFalse(passes("rossi -anna", "Anna Bianchi", NONE), "it matches no positive term either");
		Assertions.assertTrue(passes("rossi -\"anna maria\"", "Anna Rossi", NONE), "only the phrase is left out");
		Assertions.assertFalse(passes("rossi -\"anna maria\"", "Anna Maria Rossi", NONE));
	}

	@Test
	void aQueryOfNegatedTermsOnlyAdmitsEverythingNotExcluded(){
		Assertions.assertTrue(passes("-anna", "Mario Rossi", NONE));
		Assertions.assertFalse(passes("-anna", "Anna Rossi", NONE));
		Assertions.assertEquals(0, SearchMatcher.score("-anna", "Mario Rossi", NONE).matchedTokens());
	}

	@Test
	void aNegatedTermIsNotCountedAsMatched(){
		final SearchMatcher.Analysis analysis = SearchMatcher.analyse(SearchQuery.parse("rossi -anna"),
			List.of(new SearchMatcher.Segment(SearchField.DISPLAY_TEXT, "Anna Rossi")), NONE);

		Assertions.assertEquals(1, analysis.matchedTerms());
		Assertions.assertTrue(analysis.isExcluded());
	}

	@Test
	void withAllTermsEveryPositiveTermMustBeFound(){
		Assertions.assertTrue(passes("mario rossi", "Mario Bianchi", NONE), "at least one, by default");
		Assertions.assertFalse(passes("mario rossi", "Mario Bianchi", ALL));
		Assertions.assertTrue(passes("mario rossi", "Rossi Mario", ALL), "in any order");
		Assertions.assertTrue(passes("mario rossi -anna", "Rossi Mario", ALL));
		Assertions.assertFalse(passes("mario rossi -anna", "Anna Rossi Mario", ALL));
	}

	@Test
	void withAllTermsAndOnlyNegatedTermsNothingIsRequired(){
		Assertions.assertTrue(passes("-anna", "Mario Rossi", ALL));
	}

	@Test
	void theRankingIgnoresTheNegatedTerms(){
		final SearchQuery query = SearchQuery.parse("rossi -anna");
		final List<SearchMatcher.Analysis> corpus = List.of(
			SearchMatcher.analyse(query, List.of(new SearchMatcher.Segment(SearchField.DISPLAY_TEXT, "Mario Rossi")), NONE),
			SearchMatcher.analyse(query, List.of(new SearchMatcher.Segment(SearchField.DISPLAY_TEXT, "Anna Rossi")), NONE));
		final double[] scores = Bm25.score(corpus);

		Assertions.assertTrue(scores[0] > 0.);
		Assertions.assertFalse(corpus.get(0).isExcluded());
		Assertions.assertTrue(corpus.get(1).isExcluded());
	}

}
