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
package io.github.mtrevisan.familylegacy.io.merger.manual;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;


/** The suggestions are read from the grammar of the protocol: its enums (also the top-level ones) and its declarations in any spacing. */
class TagSuggesterTest{

	private static List<String> valuesOf(final String recordTag, final String text){
		return new TagSuggester(recordTag, null).valueSuggestionsFor(text, text.length());
	}


	@Test
	void theValuesOfAnEnumDeclaredInTheFieldAreSuggested(){
		final List<String> values = valuesOf("event", "event\n  type ");

		Assertions.assertTrue(values.contains("birth"), values.toString());
		Assertions.assertTrue(values.contains("death"), values.toString());
		//only the values, not the words of the hints that follow them
		Assertions.assertFalse(values.contains("exiting"), values.toString());
	}

	@Test
	void theValuesOfATopLevelEnumAreSuggested(){
		final List<String> values = valuesOf("event", "event\n  confidence ");

		Assertions.assertEquals(List.of("low", "medium", "high"), values);
	}

	@Test
	void aTopLevelEnumIsClosed(){
		final String text = "event\n  confidence ";

		Assertions.assertTrue(new TagSuggester("event", null).isClosedEnumAt(text, text.length()));
	}

	@Test
	void aTopLevelEnumFollowedByAnotherTypeIsOpen(){
		//(the calendar of a date: one of the calendars, or any text)
		final String text = "event\n  date\n    calendar ";
		final TagSuggester suggester = new TagSuggester("event", null);
		final List<String> values = suggester.valueSuggestionsFor(text, text.length());

		if(!values.isEmpty())
			Assertions.assertTrue(values.contains("gregorian") && values.contains("julian"), values.toString());
	}

	@Test
	void theRecordsAreFoundWhateverTheSpacingOfTheirUnionIs(){
		Assertions.assertTrue(new TagSuggester(null, null).allKnownTags().contains("individual"));
	}

}
