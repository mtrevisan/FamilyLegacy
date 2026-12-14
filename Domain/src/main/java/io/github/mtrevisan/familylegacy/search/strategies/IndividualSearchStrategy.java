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
package io.github.mtrevisan.familylegacy.search.strategies;

import io.github.mtrevisan.familylegacy.events.EventHelper;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.RecordDisplay;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PreferredSex;
import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateService;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.search.SearchCriteria;
import io.github.mtrevisan.familylegacy.search.SearchMode;
import io.github.mtrevisan.familylegacy.search.SearchStrategy;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.function.Predicate;


/**
 * Search strategy for Individual records.
 * Supports event‑based filters: sex, eventType, dateFrom, dateTo, locationContains.
 */
public class IndividualSearchStrategy implements SearchStrategy{

	/** The key of the filter on the (preferred) sex of the individual. */
	public static final String KEY_SEX = IndividualAttributeReader.ENUM_TYPE_SEX;
	public static final String KEY_DATE_FROM = EventReader.TAG_DATE + "_" + DateReader.TAG_FROM;
	public static final String KEY_CALENDAR_FROM = DateReader.TAG_CALENDAR + "_" + DateReader.TAG_FROM;
	public static final String KEY_DATE_TO = EventReader.TAG_DATE + "_" + DateReader.TAG_TO;
	public static final String KEY_CALENDAR_TO = DateReader.TAG_CALENDAR + "_" + DateReader.TAG_TO;

	/*
	 * The display text is a plain string shown in places that cannot draw icons (result list, confirmation messages), so the
	 * birth/death markers must be characters that the UI font (Segoe UI) contains, otherwise they are drawn as missing-glyph boxes
	 * or taken from a fallback font with different metrics.
	 * Checked with Font.canDisplay and the glyph visual bounds (font size 100):
	 *  - U+2605 (star) is not in Segoe UI;
	 *  - U+25CB/U+25CF (white/black circle) exist but have very different sizes (72 vs 43): the empty one looks twice the filled one;
	 *  - the asterisk is drawn aligned to the top of the line, and the dagger is a religious symbol;
	 *  - U+25E6 (white bullet) and U+2022 (bullet) are designed as a pair: same size (24.5 vs 24.6) and same vertical position.
	 * Do not replace them without repeating that check.
	 */
	private static final String SYMBOL_BIRTH = "◦";
	private static final String SYMBOL_DEATH = "•";
//	private static final String SYMBOL_BIRTH = "★";
//	private static final String SYMBOL_DEATH = "●";
	private static final String SEX_ABBREVIATION_MALE ="[" + I18N.t("dialog.individual.sex.abbreviation.male") + "]";
	private static final String SEX_ABBREVIATION_FEMALE = "[" + I18N.t("dialog.individual.sex.abbreviation.female") + "]";
	private static final String SEX_ABBREVIATION_UNKNOWN = "[" + I18N.t("dialog.individual.sex.abbreviation.unknown") + "]";


	private String sex;
	private String eventType;
	private String eventDateFrom;
	private String calendarFrom;
	private String eventDateTo;
	private String calendarTo;
	private String eventPlace;
	private Set<SearchMode> modes;

	private FLEFModel model;
	/** The sex assertions by individual: finding them for each record would be quadratic. */
	private Map<String, List<FLEFRecord>> sexIndex;

	private final Map<String, Integer> birthYears = new HashMap<>();
	private final Map<String, Integer> deathYears = new HashMap<>();
	private boolean lifeBoundsReady;
	private final Map<String, List<FLEFRecord>> eventsByIndividual = new HashMap<>();
	/** The events the individual is the subject of (the birth and the death are looked for among these). */
	private final Map<String, List<FLEFRecord>> principalEventsByIndividual = new HashMap<>();


	@Override
	public Predicate<FLEFRecord> buildPredicate(final SearchCriteria criteria, final FLEFModel model){
		sex = criteria.getFilterFor(KEY_SEX);
		eventType = criteria.getFilterFor(EventReader.TAG_TYPE);
		eventDateFrom = criteria.getFilterFor(KEY_DATE_FROM);
		calendarFrom = criteria.getFilterFor(KEY_CALENDAR_FROM);
		eventDateTo = criteria.getFilterFor(KEY_DATE_TO);
		calendarTo = criteria.getFilterFor(KEY_CALENDAR_TO);
		eventPlace = criteria.getFilterFor(EventReader.TAG_PLACE);
		modes = criteria.modes();

		this.model = model;
		sexIndex = PreferredSex.indexByIndividual(model);

		//the birth and death years are needed only to compare the dates with a range: parsing the dates of everybody is not done for a name
		lifeBoundsReady = false;
		//the strategy is reused by every search: the events of a previous one (or of another model) must not stay
		eventsByIndividual.clear();
		principalEventsByIndividual.clear();
		final List<FLEFRecord> participations = model.getRecordsByType(EventParticipationReader.TYPE);
		for(final FLEFRecord participation : participations){
			final String participantRef = participation.extractReferencedId(EventParticipationReader.TAG_PARTICIPANT, IndividualReader.TYPE);
			final String eventRef = FLEFRecordHelper.getChildValue(participation, EventParticipationReader.TAG_EVENT);
			if(participantRef != null && eventRef != null){
				final FLEFRecord event = model.getRecordById(eventRef);
				if(event != null){
					eventsByIndividual.computeIfAbsent(participantRef, k -> new ArrayList<>())
						.add(event);
					if(EventParticipationReader.isPrincipalRole(FLEFRecordHelper.getChildValue(participation, EventParticipationReader.TAG_ROLE)))
						principalEventsByIndividual.computeIfAbsent(participantRef, k -> new ArrayList<>())
							.add(event);
				}
			}
		}

		final boolean hasEventFilters = (StringUtils.isNotEmpty(eventType) || StringUtils.isNotEmpty(eventDateFrom)
			|| StringUtils.isNotEmpty(eventDateTo) || StringUtils.isNotEmpty(eventPlace));

		return individual -> {
			if(StringUtils.isNotEmpty(sex)){
				//an individual whose sex is not determined is not excluded
				final SexType recordSex = sexOf(individual, model);
				if(recordSex != SexType.UNKNOWN && !Strings.CI.equals(sex, recordSex.getRawSex()))
					return false;
			}

			if(hasEventFilters)
				return hasMatchingEvent(individual);

			return true;
		};
	}

	private SexType sexOf(final FLEFRecord individual, final FLEFModel model){
		return (sexIndex != null? PreferredSex.of(individual, sexIndex, model): PreferredSex.of(individual, model));
	}

	private List<FLEFRecord> sexAssertionsOf(final FLEFRecord individual, final FLEFModel model){
		return (sexIndex != null? sexIndex.getOrDefault(individual.getId(), List.of()): PreferredSex.assertions(individual.getId(), model));
	}

	private boolean hasMatchingEvent(final FLEFRecord individual){
		final String individualId = individual.getId();

		if(!lifeBoundsReady && (StringUtils.isNotEmpty(eventDateFrom) || StringUtils.isNotEmpty(eventDateTo))){
			SearchHelper.precomputeLifeBounds(birthYears, deathYears, model);
			lifeBoundsReady = true;
		}
		final Integer birthYear = birthYears.get(individualId);
		final Integer deathYear = deathYears.get(individualId);

		final List<FLEFRecord> events = eventsByIndividual.getOrDefault(individualId, List.of());
		for(final FLEFRecord event : events)
			if(matchesEvent(event, birthYear, deathYear))
				return true;
		return false;
	}

	private boolean matchesEvent(final FLEFRecord event, final Integer birthYear, final Integer deathYear){
		// Event type
		if(StringUtils.isNotEmpty(eventType)){
			final String type = EventReader.extractType(event);
			if(!Strings.CI.equals(eventType, type))
				return false;
		}

		// Date range
		if(StringUtils.isNotEmpty(eventDateFrom) || StringUtils.isNotEmpty(eventDateTo)){
			final FLEFRecord dateRecord = FLEFRecordHelper.findChild(event, EventReader.TAG_DATE);
			final Integer fromYear = (StringUtils.isNotEmpty(eventDateFrom)
				? SearchHelper.extractYear(eventDateFrom, calendarFrom)
				: null);
			final Integer toYear = (StringUtils.isNotEmpty(eventDateTo)
				? SearchHelper.extractYear(eventDateTo, calendarTo)
				: null);
			if((fromYear != null || toYear != null)
					&& !SearchHelper.isDateInRange(dateRecord, birthYear, deathYear, fromYear, toYear))
				return false;
		}

		// Place
		if(StringUtils.isNotEmpty(eventPlace)){
			final FLEFRecord placeCitation = FLEFRecordHelper.findChild(event, PlaceReader.TYPE);
			if(placeCitation != null && placeCitation.getTheOnlyChild() != null){
				final String placeId = placeCitation.getTheOnlyChild().getValue();
				final FLEFRecord placeRecord = model.getRecordById(placeId);
				final String place = RecordDisplay.describe(placeRecord, model);
				if(!SearchHelper.matches(place, eventPlace, modes))
					return false;
			}
		}

		return true;
	}


	@Override
	public String getDisplayText(final FLEFRecord record, final FLEFModel model){
		String baseDisplayText = RecordDisplay.describe(record, model);
		final SexType recordSex = sexOf(record, model);
		if(recordSex == SexType.MALE)
			baseDisplayText = SEX_ABBREVIATION_MALE + StringUtils.SPACE + baseDisplayText;
		else if(recordSex == SexType.FEMALE)
			baseDisplayText = SEX_ABBREVIATION_FEMALE + StringUtils.SPACE + baseDisplayText;
		else if(!sexAssertionsOf(record, model).isEmpty())
			//there are assertions, but none prevails
			baseDisplayText = SEX_ABBREVIATION_UNKNOWN + StringUtils.SPACE + baseDisplayText;

		String birthDate = null;
		String birthPlace = null;
		String deathDate = null;
		String deathPlace = null;

		final List<FLEFRecord> events = principalEventsByIndividual.getOrDefault(record.getId(), List.of());
		//"the" birth and "the" death are the preferred ones (the protocol rules)
		final FLEFRecord birth = EventHelper.preferredOfType(events, EventReader.ENUM_TYPE_BIRTH, model);
		if(birth != null){
			birthDate = DateService.getDateDisplayText(birth);
			birthPlace = PlaceCitationReader.extractPlace(birth, model);
		}
		final FLEFRecord death = EventHelper.preferredOfType(events, EventReader.ENUM_TYPE_DEATH, model);
		if(death != null){
			deathDate = DateService.getDateDisplayText(death);
			deathPlace = PlaceCitationReader.extractPlace(death, model);
		}

		final StringJoiner details = new StringJoiner(", ", " (", ")");
		details.setEmptyValue(StringUtils.EMPTY);

		if(birthDate != null || birthPlace != null)
			details.add(SYMBOL_BIRTH + StringUtils.SPACE + SearchHelper.joinNonNull(" - ", birthDate, birthPlace));
		if(deathDate != null || deathPlace != null)
			details.add(SYMBOL_DEATH + StringUtils.SPACE + SearchHelper.joinNonNull(" - ", deathDate, deathPlace));

		return baseDisplayText + details;
	}

}
