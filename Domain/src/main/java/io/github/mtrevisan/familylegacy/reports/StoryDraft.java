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
package io.github.mtrevisan.familylegacy.reports;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.RecordAddress;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.reports.i18n.ReportLabels;
import io.github.mtrevisan.familylegacy.reports.i18n.ReportLanguage;
import io.github.mtrevisan.familylegacy.reports.index.RelationIndex;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;


/**
 * A draft of the story of an individual, written from the facts of the file (FTM's <em>Smart Stories</em>): the sentences that the reports
 * already compose ({@link IndividualNarrator}), each one a Markdown link to the event or the attribute it comes from
 * ({@code [Anna was born in Rome.](flef:E12)}), so that the story keeps its evidence and is found by <em>Stories Citing This</em>.
 * <p>
 * Nothing is written to the file here: the draft is a text that the user reads, completes and saves (or not).
 */
public final class StoryDraft{

	/** The draft of a story. */
	public record Draft(String name, String text, int linked){}


	private StoryDraft(){}


	/**
	 * @param model	The model.
	 * @param person	The individual.
	 * @param language	The language the sentences are written in.
	 * @return	The draft, {@code null} if the file holds no fact of the individual to tell (nothing would be linked).
	 */
	public static Draft of(final FLEFModel model, final FLEFRecord person, final ReportLanguage language){
		if(model == null || person == null)
			return null;

		final ReportLabels labels = new ReportLabels(language);
		final IndividualNarrator narrator = new IndividualNarrator(model, RelationIndex.build(model), labels);
		final List<String> sentences = new ArrayList<>();
		int linked = 0;
		for(final IndividualNarrator.Fact fact : narrator.narrateFacts(person)){
			final String address = addressOf(fact.source());
			if(address == null)
				sentences.add(fact.text());
			else{
				sentences.add("[" + StringUtils.replaceEach(fact.text(), new String[]{"[", "]"}, new String[]{"\\[", "\\]"}) + "](" + address + ")");
				linked ++;
			}
		}
		if(linked == 0)
			return null;

		return new Draft(PersonNames.plain(person, GivenNameStyle.ALL, StringUtils.EMPTY), String.join(StringUtils.SPACE, sentences), linked);
	}

	private static String addressOf(final FLEFRecord source){
		final String id = (source != null? source.getId(): null);
		return (RecordAddress.parse(id) != null? RecordAddress.of(id): null);
	}

}
