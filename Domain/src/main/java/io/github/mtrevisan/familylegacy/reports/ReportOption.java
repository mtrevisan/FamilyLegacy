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

import io.github.mtrevisan.familylegacy.reports.i18n.ReportDateFormat;
import io.github.mtrevisan.familylegacy.reports.index.CollateralScope;
import io.github.mtrevisan.reports.ImageAlignment;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;


/**
 * An option of a report that the user can choose: one for each setting of {@link ReportConfig} but the language and the privacy policy, with
 * what its value is in the default configuration and in the ones with every option on or off.
 */
public enum ReportOption{

	SHOW_PRIVACY_DETAILS(ReportConfig::showPrivacyDetails, false),
	AUDIT(ReportConfig::audit, false),
	HEADER(ReportConfig::header, true),
	INTRODUCTION(ReportConfig::introduction, true),
	PATERNAL_ANCESTRY(ReportConfig::paternalAncestry, true),
	MATERNAL_ANCESTRY(ReportConfig::maternalAncestry, true),
	DESCENDANTS(ReportConfig::descendants, true),
	DIRECT_RELATIONS(ReportConfig::directRelations, false),
	INDIRECT_RELATIONS(ReportConfig::indirectRelations, false),
	COLLATERAL_SCOPE(ReportConfig::collateralScope, CollateralScope.NONE, CollateralScope.EXTENDED, CollateralScope.NONE),
	GENERATIONS(ReportConfig::generations, 0, 0, 0),
	FIRST_GENERATION(ReportConfig::firstGeneration, 0, 0, 0),
	GENERATION_ORDER(ReportConfig::generationOrder, GenerationOrder.NEAREST_FIRST, GenerationOrder.FARTHEST_FIRST, GenerationOrder.NEAREST_FIRST),
	PERSON_ORDER(ReportConfig::personOrder, PersonOrder.ALPHABETICAL, PersonOrder.BIRTH_DATE, PersonOrder.ALPHABETICAL),
	DATE_FORMAT(ReportConfig::dateFormat, ReportDateFormat.AS_RECORDED, ReportDateFormat.AS_RECORDED, ReportDateFormat.AS_RECORDED),
	NOTES(ReportConfig::notes, true),
	SOURCES(ReportConfig::sources, true),
	MEDIA(ReportConfig::media, true),
	EVIDENCE(ReportConfig::evidence, false),
	CONTEXT_AND_RESEARCH(ReportConfig::contextAndResearch, false),
	CULTURAL_NORMS(ReportConfig::culturalNorms, false),
	HISTORIC_EVENTS(ReportConfig::historicEvents, true),
	REPOSITORIES(ReportConfig::repositories, true),
	INCLUDE_ORIGINAL_SOURCES(ReportConfig::includeOriginalSources, true),
	GROUP_SOURCES_BY_KIND(ReportConfig::groupSourcesByKind, false),
	GROUPS(ReportConfig::groups, true),
	GROUP_MEMBERS(ReportConfig::groupMembers, true),
	GROUP_SUBGROUPS(ReportConfig::groupSubgroups, true),
	GROUP_ATTRIBUTES(ReportConfig::groupAttributes, true),
	EVENT_FULL_PARTICIPANTS(ReportConfig::eventFullParticipants, false),
	COVERAGE_REPORT(ReportConfig::coverageReport, false),
	TIMELINE(ReportConfig::timeline, false),
	LIFESPAN_COMPARISON(ReportConfig::lifespanComparison, false),
	INDEX_INDIVIDUALS(ReportConfig::indexIndividuals, true),
	INDEX_PLACES(ReportConfig::indexPlaces, true),
	INCLUDE_DESCRIPTIONS(ReportConfig::includeDescriptions, true),
	INCLUDE_PICTURES(ReportConfig::includePictures, true),
	NUMBERING(ReportConfig::numbering, NumberingSystem.AUTO, NumberingSystem.AUTO, NumberingSystem.NONE),
	BOLD_DIRECT_ANCESTORS(ReportConfig::boldDirectAncestors, false),
	CROSS_REFERENCES(ReportConfig::crossReferences, false),
	GIVEN_NAMES(ReportConfig::givenNames, GivenNameStyle.ALL, GivenNameStyle.FIRST_AND_INITIALS, GivenNameStyle.ALL),
	UNKNOWN_NAME(ReportConfig::unknownName, "", "?", ""),
	INDEX_YEARS(ReportConfig::indexYears, true),
	NOTES_PLACEMENT(ReportConfig::notesPlacement, TextPlacement.INLINE, TextPlacement.SECTION, TextPlacement.INLINE),
	SOURCES_PLACEMENT(ReportConfig::sourcesPlacement, TextPlacement.INLINE, TextPlacement.SECTION, TextPlacement.INLINE),
	LONG_TEXT_LINES(ReportConfig::longTextLines, 6, 3, 0),
	PRINCIPAL_SOURCES_ONLY(ReportConfig::principalSourcesOnly, false),
	SOURCE_LOCATOR(ReportConfig::sourceLocator, true),
	MEDIA_PLACEMENT(ReportConfig::mediaPlacement, MediaPlacement.SECTION, MediaPlacement.SECTION, MediaPlacement.SECTION),
	IMAGES_PER_PAGE(ReportConfig::imagesPerPage, 0, 2, 0),
	MAX_IMAGE_MEGAPIXELS(ReportConfig::maxImageMegapixels, 0, 2, 0),
	THUMBNAIL_SIZE(ReportConfig::thumbnailSize, 0, 200, 0),
	PORTRAIT_MODE(ReportConfig::portraitMode, PortraitMode.WHOLE, PortraitMode.CROP_WITHOUT_ORIGINAL, PortraitMode.WHOLE),
	PORTRAIT_NAME_TITLE(ReportConfig::portraitNameTitle, false),
	PORTRAIT_ALIGNMENT(ReportConfig::portraitAlignment, ImageAlignment.DEFAULT, ImageAlignment.WRAP_RIGHT, ImageAlignment.DEFAULT),
	CONFLICT_FILTER(ReportConfig::conflictFilter, ConflictFilter.ALL, ConflictFilter.UNRESOLVED, ConflictFilter.ALL),
	CONFLICT_CONFIDENCE(ReportConfig::conflictConfidence, ConflictConfidence.ALL, ConflictConfidence.LOW, ConflictConfidence.ALL),
	CONFLICT_RECORD_TYPE(ReportConfig::conflictRecordType, ConflictRecordType.ALL, ConflictRecordType.EVENT, ConflictRecordType.ALL),
	HYPOTHESIS_FILTER(ReportConfig::hypothesisFilter, HypothesisFilter.ALL, HypothesisFilter.OPEN, HypothesisFilter.ALL),
	HYPOTHESIS_RECORD_TYPE(ReportConfig::hypothesisRecordType, HypothesisRecordType.ALL, HypothesisRecordType.INDIVIDUAL, HypothesisRecordType.ALL),
	SURNAME_PLACE_LEVEL(ReportConfig::surnamePlaceLevel, SurnamePlaceLevel.PLACE, SurnamePlaceLevel.PROVINCE, SurnamePlaceLevel.PLACE),
	SURNAME_PERIOD(ReportConfig::surnamePeriod, SurnamePeriod.WHOLE, SurnamePeriod.CENTURY, SurnamePeriod.WHOLE),
	SURNAME_ALL_NAMES(ReportConfig::surnameAllNames, true),
	SURNAME_SIMILAR(ReportConfig::surnameSimilar, false),
	STORIES(ReportConfig::stories, StoryPlacement.SECTION, StoryPlacement.SECTION, StoryPlacement.EXCLUDE),
	RESEARCH_NOTES(ReportConfig::researchNotes, true),
	CITATION_STYLE(ReportConfig::citationStyle, CitationStyle.NUMBERED, CitationStyle.AUTHOR_YEAR, CitationStyle.NUMBERED),
	GENERATED_STORIES(ReportConfig::generatedStories, true);


	private static final Map<String, ReportOption> BY_COMPONENT = new HashMap<>();
	static{
		for(final ReportOption option : values())
			BY_COMPONENT.put(option.componentName(), option);
	}


	private final Function<ReportConfig, Object> reader;
	private final Object defaultValue;
	private final Object onValue;
	private final Object offValue;


	/** A flag: on and off are {@code true} and {@code false}. */
	ReportOption(final Function<ReportConfig, Object> reader, final boolean defaultValue){
		this(reader, defaultValue, true, false);
	}

	/**
	 * @param reader	Reads the option from a configuration.
	 * @param defaultValue	The value of the default configuration.
	 * @param onValue	The value in a configuration with every option on (the one that changes the report most).
	 * @param offValue	The value in a configuration with every option off (the one that leaves the report as it is).
	 */
	ReportOption(final Function<ReportConfig, Object> reader, final Object defaultValue, final Object onValue, final Object offValue){
		this.reader = reader;
		this.defaultValue = defaultValue;
		this.onValue = onValue;
		this.offValue = offValue;
	}

	/** @return	The option that is the component of {@link ReportConfig} with the name, {@code null} if the component is not an option. */
	static ReportOption ofComponent(final String name){
		return BY_COMPONENT.get(name);
	}

	/** @return	The value this option has in the default configuration. */
	public Object defaultValue(){
		return defaultValue;
	}

	/** @return	The value this option has in a configuration with every option on or off (see {@link ReportConfig#uniform}). */
	public Object uniformValue(final boolean on){
		return (on? onValue: offValue);
	}

	/**
	 * @param config	A configuration.
	 * @return	The value this option has in the configuration.
	 */
	public Object valueIn(final ReportConfig config){
		return reader.apply(config);
	}

	/** @return	The name of the component of {@link ReportConfig} this option is ({@code PATERNAL_ANCESTRY} is {@code paternalAncestry}). */
	public String componentName(){
		final StringBuilder sb = new StringBuilder();
		boolean upper = false;
		for(final char c : name().toLowerCase(Locale.ROOT).toCharArray()){
			if(c == '_')
				upper = true;
			else{
				sb.append(upper? Character.toUpperCase(c): c);
				upper = false;
			}
		}
		return sb.toString();
	}

}
