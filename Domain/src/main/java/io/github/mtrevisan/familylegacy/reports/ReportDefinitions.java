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
import io.github.mtrevisan.reports.ReportDocument;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;


/**
 * The table of the {@link ReportDefinition} of each {@link ReportType}: to add a report type, add its constant to {@link ReportType} and one
 * line here (then the operation that opens it, the title in the message bundle and the help page). A type with no definition fails when the
 * class is loaded.
 */
public final class ReportDefinitions{

	private static final UnaryOperator<ReportConfig> AS_CHOSEN = UnaryOperator.identity();
	/** One sub-report for each person (the introduction and the life story): no ancestry, descendants or relations of its own. */
	private static final UnaryOperator<ReportConfig> PER_PERSON = base -> ReportBuilder.withNarrative(base, true, false, false, false, false, false);

	private static final Map<ReportType, ReportDefinition> DEFINITIONS = new EnumMap<>(ReportType.class);

	static{
		//reports of a record: the generator dispatches by the kind of the record
		recordReport(ReportType.INDIVIDUAL, ReportSubject.INDIVIDUAL, AS_CHOSEN);
		recordReport(ReportType.GROUP, ReportSubject.GROUP, AS_CHOSEN);
		recordReport(ReportType.PLACE, ReportSubject.PLACE, AS_CHOSEN);
		recordReport(ReportType.SOURCE, ReportSubject.SOURCE, AS_CHOSEN);
		recordReport(ReportType.RESEARCH_QUESTION, ReportSubject.RESEARCH_QUESTION, AS_CHOSEN);
		//the research of the question is the argument itself: the "Research" section of the other reports would tell it again
		recordReport(ReportType.GPS_PROOF, ReportSubject.RESEARCH_QUESTION, base -> base.with(ReportOption.CONTEXT_AND_RESEARCH, false));
		recordReport(ReportType.BIBLIOGRAPHY, ReportSubject.ANY_RECORD, ReportBuilder::withSourcesFocus, true);
		recordReport(ReportType.RESEARCH_PROGRESS, ReportSubject.ANY_RECORD, ReportBuilder::withResearchFocus);
		define(ReportType.RELATIONSHIP, ReportSubject.INDIVIDUAL,
			(type, model, root, config, listener) -> new ReportGenerator(model, root, config, type).generate(listener),
			base -> ReportBuilder.withNarrative(base, base.introduction(), false, false, false, true, true)
				.with(ReportOption.INDEX_PLACES, false),
			(type, root) -> (root == null || ReportContext.rootKindOf(root) == ReportContext.RootKind.INDIVIDUAL?
				//the relations of a person, with the front matter and the index of the individuals: nothing of the life
				allBut(ReportOption.HEADER, ReportOption.INTRODUCTION, ReportOption.DIRECT_RELATIONS, ReportOption.INDIRECT_RELATIONS, ReportOption.INDEX_INDIVIDUALS, ReportOption.INDEX_YEARS, ReportOption.GIVEN_NAMES, ReportOption.UNKNOWN_NAME,
					ReportOption.BOLD_DIRECT_ANCESTORS):
				ReportBuilder.recordReportNotApplicable(type, root)),
			false);

		//reports of the lines of a person: a sub-report for each person
		define(ReportType.ANCESTOR, ReportSubject.INDIVIDUAL,
			(type, model, root, config, listener) -> new AncestorReportGenerator(model, root, config).generate(listener), PER_PERSON,
			(type, root) -> ReportBuilder.personBookNotApplicable(false), false);
		define(ReportType.DESCENDANT, ReportSubject.INDIVIDUAL,
			(type, model, root, config, listener) -> new DescendantReportGenerator(model, root, config).generate(listener), PER_PERSON,
			(type, root) -> ReportBuilder.personBookNotApplicable(false), false);
		define(ReportType.FAMILY_BOOK, ReportSubject.WHOLE_FILE,
			(type, model, root, config, listener) -> new FamilyBookGenerator(model, config).generate(listener), PER_PERSON,
			(type, root) -> ReportBuilder.personBookNotApplicable(true), false);

		//reports of a person with few options
		define(ReportType.FAMILY_GROUP_SHEET, ReportSubject.INDIVIDUAL,
			(type, model, root, config, listener) -> new FamilyGroupSheetGenerator(model, root, config).generate(listener), AS_CHOSEN,
			//the parents and the children of each union: only the front matter and the way the dates are written have a meaning
			(type, root) -> allBut(ReportOption.HEADER, ReportOption.DATE_FORMAT, ReportOption.GIVEN_NAMES, ReportOption.UNKNOWN_NAME), false);
		define(ReportType.END_OF_LINE, ReportSubject.INDIVIDUAL,
			(type, model, root, config, listener) -> new EndOfLineGenerator(model, root, config).generate(listener), AS_CHOSEN,
			//the ancestors with no known parents, as far as the generations asked
			(type, root) -> allBut(ReportOption.HEADER, ReportOption.DATE_FORMAT, ReportOption.GENERATIONS, ReportOption.GIVEN_NAMES, ReportOption.UNKNOWN_NAME), false);
		define(ReportType.PEDIGREE_COLLAPSE, ReportSubject.INDIVIDUAL,
			(type, model, root, config, listener) -> new PedigreeCollapseGenerator(model, root, config).generate(listener), AS_CHOSEN,
			//the ancestors by generation, with the names of the ones that repeat
			(type, root) -> allBut(ReportOption.HEADER, ReportOption.GENERATIONS, ReportOption.GIVEN_NAMES, ReportOption.UNKNOWN_NAME), false);
		define(ReportType.KINSHIP, ReportSubject.INDIVIDUAL,
			(type, model, root, config, listener) -> new KinshipReportGenerator(model, root, config).generate(listener), AS_CHOSEN,
			//the blood relatives of a person with the dates of birth and death
			(type, root) -> allBut(ReportOption.HEADER, ReportOption.DATE_FORMAT, ReportOption.GENERATIONS, ReportOption.GIVEN_NAMES, ReportOption.UNKNOWN_NAME), false);
		define(ReportType.FAN, ReportSubject.INDIVIDUAL,
			(type, model, root, config, listener) -> new FanReportGenerator(model, root, config).generate(listener), AS_CHOSEN,
			//the people who appear with a person, with the kinship, the roles, the period and the places
			(type, root) -> allBut(ReportOption.HEADER, ReportOption.GIVEN_NAMES, ReportOption.UNKNOWN_NAME), false);

		//reports of the whole file: only the front matter (and the names) have a meaning, the privacy policy hides what it hides
		define(ReportType.FULL_BIBLIOGRAPHY, ReportSubject.WHOLE_FILE,
			(type, model, root, config, listener) -> new FullBibliographyGenerator(model, config).generate(listener), AS_CHOSEN,
			//a catalogue of the sources: the front matter, the notes, the citations and the evidence of the sources
			(type, root) -> allBut(ReportOption.SHOW_PRIVACY_DETAILS, ReportOption.AUDIT, ReportOption.HEADER, ReportOption.NOTES, ReportOption.RESEARCH_NOTES, ReportOption.STORIES, ReportOption.SOURCES, ReportOption.EVIDENCE, ReportOption.GROUP_SOURCES_BY_KIND,
				ReportOption.GIVEN_NAMES, ReportOption.UNKNOWN_NAME), true);
		fileReport(ReportType.TO_VERIFY, (model, config, listener) -> new ToVerifyGenerator(model, config).generate(listener),
			only(ReportOption.HEADER, ReportOption.GIVEN_NAMES, ReportOption.UNKNOWN_NAME));
		fileReport(ReportType.TAGGED_RECORDS, (model, config, listener) -> new TaggedRecordsGenerator(model, config).generate(listener),
			only(ReportOption.HEADER, ReportOption.GIVEN_NAMES, ReportOption.UNKNOWN_NAME));
		fileReport(ReportType.CONFLICTS,
			(model, config, listener) -> new ConflictReportGenerator(model, config, ConflictFinder.provided()).generate(listener),
			only(ReportOption.HEADER, ReportOption.GIVEN_NAMES, ReportOption.UNKNOWN_NAME, ReportOption.CONFLICT_FILTER, ReportOption.CONFLICT_CONFIDENCE, ReportOption.CONFLICT_RECORD_TYPE));
		fileReport(ReportType.IDENTITY_HYPOTHESES,
			(model, config, listener) -> new IdentityHypothesesGenerator(model, config).generate(listener),
			only(ReportOption.HEADER, ReportOption.GIVEN_NAMES, ReportOption.UNKNOWN_NAME, ReportOption.HYPOTHESIS_FILTER, ReportOption.HYPOTHESIS_RECORD_TYPE));
		fileReport(ReportType.SURNAMES, (model, config, listener) -> new SurnamesGenerator(model, config).generate(listener),
			only(ReportOption.HEADER, ReportOption.GIVEN_NAMES, ReportOption.UNKNOWN_NAME, ReportOption.SURNAME_PLACE_LEVEL, ReportOption.SURNAME_PERIOD, ReportOption.SURNAME_ALL_NAMES, ReportOption.SURNAME_SIMILAR));
		define(ReportType.STORIES_BOOK, ReportSubject.OPTIONAL_RECORD,
			(type, model, root, config, listener) -> new StoriesBookGenerator(model, root, config).generate(listener), AS_CHOSEN,
			//the stories of the file, one chapter each: only the front matter, the way the dates and the names are written have a meaning
			(type, root) -> allBut(ReportOption.HEADER, ReportOption.DATE_FORMAT, ReportOption.GIVEN_NAMES, ReportOption.UNKNOWN_NAME, ReportOption.GENERATED_STORIES), false);
		fileReport(ReportType.DATABASE_SUMMARY, (model, config, listener) -> new DatabaseSummaryGenerator(model, config).generate(listener),
			only(ReportOption.HEADER));

		for(final ReportType type : ReportType.values())
			if(!DEFINITIONS.containsKey(type))
				throw new IllegalStateException("No definition for the report type " + type + ": add it to ReportDefinitions");
	}


	private ReportDefinitions(){}


	/** @return	The definition of the report type. */
	public static ReportDefinition of(final ReportType type){
		return DEFINITIONS.get(type);
	}


	private static void define(final ReportType type, final ReportSubject subject, final ReportDefinition.Generator generator,
			final UnaryOperator<ReportConfig> tailoring, final ReportDefinition.NotApplicable notApplicable, final boolean listsSources){
		DEFINITIONS.put(type, new ReportDefinition(subject, generator, tailoring, notApplicable, listsSources));
	}

	private static void recordReport(final ReportType type, final ReportSubject subject, final UnaryOperator<ReportConfig> tailoring){
		recordReport(type, subject, tailoring, false);
	}

	private static void recordReport(final ReportType type, final ReportSubject subject, final UnaryOperator<ReportConfig> tailoring,
			final boolean listsSources){
		define(type, subject, (t, model, root, config, listener) -> new ReportGenerator(model, root, config, t).generate(listener), tailoring,
			ReportBuilder::recordReportNotApplicable, listsSources);
	}

	private static void fileReport(final ReportType type, final FileGenerator generator, final ReportDefinition.NotApplicable notApplicable){
		define(type, ReportSubject.WHOLE_FILE, (t, model, root, config, listener) -> generator.generate(model, config, listener), AS_CHOSEN,
			notApplicable, false);
	}

	/** @return	Tells that only the given options have a meaning: all the others change nothing. */
	private static ReportDefinition.NotApplicable only(final ReportOption... used){
		final Set<ReportOption> complement = allBut(used);
		return (type, root) -> complement;
	}

	/** @return	All the options but the given ones (the ones the report uses). */
	private static Set<ReportOption> allBut(final ReportOption... used){
		return EnumSet.complementOf(EnumSet.of(used[0], used));
	}


	/** Writes the document of a report on the whole file. */
	@FunctionalInterface
	private interface FileGenerator{

		ReportDocument generate(FLEFModel model, ReportConfig config, ReportProgressListener listener);

	}

}
