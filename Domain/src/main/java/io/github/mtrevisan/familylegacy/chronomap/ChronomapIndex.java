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
package io.github.mtrevisan.familylegacy.chronomap;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.GeoCoordinate;
import io.github.mtrevisan.familylegacy.io.model.readers.GroupAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PreferredAssertion;
import io.github.mtrevisan.familylegacy.io.model.readers.date.CalendarYears;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateNormalizer;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.NormalizedDate;
import io.github.mtrevisan.familylegacy.io.model.readers.date.TemporalSpan;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.privacy.PrivacyService;
import org.apache.commons.lang3.StringUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CopyOnWriteArrayList;


/**
 * Index of geo-referenced temporal anchors, plus the global temporal
 * range of the whole FLEF file.
 * <p>
 * An anchor is a position valid over a time interval. Events are anchors
 * of zero duration; attributes with {@code valid_from} / {@code valid_to}
 * are anchors with a real duration. The chronomap overlay uses anchors
 * to interpolate the position of an individual or group at any point in
 * time.
 */
public final class ChronomapIndex{

	/** The prefix of the kind of an anchor that comes from an event: {@code event:birth}. */
	private static final String KIND_EVENT_PREFIX = EventReader.TYPE.toLowerCase(Locale.ROOT) + ":";
	/**
	 * Maximum plausible human lifespan, used when no death record exists.
	 * Once a person would be older than this, the person is considered no
	 * longer alive.
	 */
	private static final int MAX_PLAUSIBLE_AGE_YEARS = 120;

	/** Same cap, expressed as a JDN offset from the birth date. */
	private static final long MAX_PLAUSIBLE_AGE_JDN = (long)(MAX_PLAUSIBLE_AGE_YEARS * 365.2425);
	/** The Julian Day Number of the day 0 of {@link java.time.LocalDate#toEpochDay()} (1970-01-01). */
	private static final long JDN_OF_EPOCH_DAY_ZERO = 2_440_588L;
	/** The earliest date that can be on the axis: about the year 5000 BC. */
	private static final long LOWEST_PLAUSIBLE_JDN = -105_000L;

	/** Average length of a Gregorian year, in days. */
	public static final double DAYS_PER_YEAR = 365.2425;


	private final FLEFModel model;
	private final PlaceCoordinateResolver placeResolver;

	/** Not final: rebuilt after a background geocoding pass. */
	private volatile Map<String, List<GeoAnchor>> anchorsByOwner;
	private final List<Runnable> rebuildListeners = new CopyOnWriteArrayList<>();

	/**
	 * Earliest birth event per owner, or absent. Populated at build time
	 * from every event participation, regardless of whether the event
	 * carries coordinates. This is what makes the liveness test accurate:
	 * the anchor list only contains events with a geographic position, so
	 * a birth without coordinates would be invisible to it.
	 */
	private volatile Map<String, Long> birthJdnByOwner = new HashMap<>();
	/** The preferred birth date as it was written (its calendar), to count the age by the anniversaries of that calendar. */
	private volatile Map<String, NormalizedDate> birthDateByOwner = new HashMap<>();

	/** Earliest death event per owner, or absent. Populated at build time. */
	private volatile Map<String, Long> deathJdnByOwner = new HashMap<>();


	public ChronomapIndex(final FLEFModel model, final PlaceCoordinateResolver placeResolver){
		this.model = model;
		this.placeResolver = placeResolver;
		this.anchorsByOwner = build();

		buildLifeEventIndex();
	}


	/* ======================================================================
	 *                          Public API
	 * ====================================================================== */

	public List<GeoAnchor> anchorsOf(final String ownerId){
		return anchorsByOwner.getOrDefault(ownerId, List.of());
	}

	public Set<String> owners(){
		return anchorsByOwner.keySet();
	}

	/**
	 * Returns the distinct event types carried by the anchors, sorted
	 * alphabetically. Used by the UI to populate the event type filter.
	 *
	 * @return the distinct event types; never {@code null}
	 */
	public Set<String> eventTypes(){
		final Set<String> types = new TreeSet<>();
		for(final List<GeoAnchor> list : anchorsByOwner.values())
			for(final GeoAnchor a : list)
				if(a.kind().startsWith(KIND_EVENT_PREFIX))
					types.add(a.kind()
						.substring(KIND_EVENT_PREFIX.length()));
		return types;
	}

	/**
	 * Rebuilds the geo-event index from the model. Call this after the
	 * place resolver has geocoded new places, so the events of those
	 * places appear in the index.
	 */
	public void rebuild(){
		anchorsByOwner = build();

		buildLifeEventIndex();

		for(final Runnable listener : rebuildListeners)
			listener.run();
	}

	/** Registers a listener called (on the thread that rebuilds) every time the index is rebuilt. */
	public void addRebuildListener(final Runnable listener){
		rebuildListeners.add(listener);
	}

	/** Stops telling the listener (a view that goes away must not stay reachable from an index that outlives it). */
	public void removeRebuildListener(final Runnable listener){
		rebuildListeners.remove(listener);
	}

	/**
	 * Computes the global temporal range of the whole FLEF file, walking
	 * every record and every date-bearing child. Returns {@code null}
	 * when no date is found.
	 *
	 * @return {@code long[]{minJdn, maxJdn}}, or {@code null}
	 */
	public long[] computeGlobalDateRange(){
		long min = Long.MAX_VALUE;
		long max = Long.MIN_VALUE;
		//a date outside a plausible window (a typo such as the year 9999) must not stretch the axis
		final long lowest = LOWEST_PLAUSIBLE_JDN;
		final long highest = LocalDate.now()
			.plusYears(1)
			.toEpochDay() + JDN_OF_EPOCH_DAY_ZERO;

		final List<FLEFRecord> records = model.getRecords();
		for(final FLEFRecord record : records){
			for(final String tag : DateReader.DATE_TAGS){
				final FLEFRecord dateStruct = FLEFRecordHelper.findChild(record, tag);
				if(dateStruct == null)
					continue;

				final TemporalSpan span = DateNormalizer.normalize(dateStruct);
				if(span == null)
					continue;

				//an open start ("before 1850") counts through its end
				final long[] bounds = new long[]{
					(span.start() != null? span.start().jdn(): Long.MIN_VALUE),
					(span.end() != null? span.end().jdn(): Long.MIN_VALUE)};
				for(final long jdn : bounds){
					if(jdn < lowest || jdn > highest)
						continue;

					if(jdn < min)
						min = jdn;
					if(jdn > max)
						max = jdn;
				}
			}
		}
		return (min == Long.MAX_VALUE? null: new long[]{min, max});
	}

	/**
	 * @param ownerId	The identifier of the individual.
	 * @param jdn	The day.
	 * @return	The completed years of the individual at the day, counted by the anniversaries of the birth in the calendar of the birth date (not
	 * 	by a mean length of the year); {@code null} if the birth is not known, or it is later than the day.
	 */
	public Integer ageAt(final String ownerId, final long jdn){
		final NormalizedDate date = (ownerId != null? birthDateByOwner.get(ownerId): null);
		if(date != null){
			final int[] age = CalendarYears.age(date, jdn, jdn);
			return (age != null? age[1]: null);
		}

		final Long born = effectiveBirthJdn(ownerId);
		return (born != null && jdn >= born? (int)Math.floor((jdn - born) / DAYS_PER_YEAR): null);
	}

	/** Julian Day Number of the preferred birth, or {@code null}. */
	public Long birthJdnOf(final String ownerId){
		return (ownerId != null? birthJdnByOwner.get(ownerId): null);
	}

	/** Julian Day Number of the preferred death, or {@code null}. */
	public Long deathJdnOf(final String ownerId){
		return (ownerId != null? deathJdnByOwner.get(ownerId): null);
	}

	/**
	 * Returns the Julian Day Number to use as "birth" for the liveness
	 * test: the preferred birth event when present, otherwise
	 * the earliest anchor with a defined start date.
	 * <p>
	 * The distinction matters because a birth event without a
	 * geographic position is not an anchor, and would therefore be
	 * invisible to the anchor list alone. Using the life-event index
	 * first guarantees that a person whose birth is recorded but not
	 * geocoded is still treated as alive from the correct date.
	 *
	 * @param ownerId the individual or group id; may be {@code null}
	 * @return the JDN of the effective birth, or {@code null} when
	 *         neither a birth event nor a usable anchor exists
	 */
	public Long effectiveBirthJdn(final String ownerId){
		if(ownerId == null)
			return null;

		final Long fromIndex = birthJdnByOwner.get(ownerId);
		if(fromIndex != null)
			return fromIndex;

		// Fall back to the earliest anchor with a defined start.
		long firstJdn = Long.MAX_VALUE;
		for(final GeoAnchor a : anchorsOf(ownerId))
			if(a.startJdn() != Long.MIN_VALUE && a.startJdn() < firstJdn)
				firstJdn = a.startJdn();
		return (firstJdn == Long.MAX_VALUE? null: firstJdn);
	}

	/**
	 * Returns whether the given owner is considered alive at the given
	 * time, using a single heuristic shared by all the temporal views.
	 * <p>
	 * A person is alive when all of the following hold:
	 * <ul>
	 *   <li>the effective birth (see {@link #effectiveBirthJdn(String)})
	 *       is not after the given time;</li>
	 *   <li>no death event is on or before the given time;</li>
	 *   <li>when no death is recorded, the time does not exceed the
	 *       birth date by more than {@link #MAX_PLAUSIBLE_AGE_JDN}.</li>
	 * </ul>
	 * Unlike a purely anchor-based test, this method uses the life-event
	 * index for birth and death dates, so events without geographic
	 * coordinates are taken into account. The position of the marker (if
	 * any) is still derived from the anchors by the caller; this method
	 * only answers the liveness question.
	 * <p>
	 * The same method is used by the chronomap marker layer and by the
	 * Agora panel, so that the set of people shown on the map and the
	 * set of people listed by the Agora always coincide.
	 *
	 * @param ownerId the individual or group id; may be {@code null}
	 * @param time    the time, as a Julian Day Number
	 * @return {@code true} when the owner is alive at the given time
	 */
	public boolean isAliveAt(final String ownerId, final double time){
		if(ownerId == null)
			return false;

		final Long bornJdn = effectiveBirthJdn(ownerId);
		if(bornJdn == null)
			return false;

		// Not yet born.
		if(time < bornJdn)
			return false;

		// Dead: a recorded death closes the interval.
		final Long deathJdn = deathJdnByOwner.get(ownerId);
		if(deathJdn != null)
			return time <= deathJdn;

		// No death recorded: cap at the maximum plausible age.
		return time <= bornJdn + MAX_PLAUSIBLE_AGE_JDN;
	}


	/* ======================================================================
	 *                          Build
	 * ====================================================================== */

	private Map<String, List<GeoAnchor>> build(){
		final Map<String, List<GeoAnchor>> result = new HashMap<>();

		// 1. Events: zero-duration anchors.
		final List<FLEFRecord> eventParticipations = PrivacyService.visible(model, model.getRecordsByType(EventParticipationReader.TYPE));
		for(final FLEFRecord eventParticipation : eventParticipations){
			final String ownerId = extractParticipantId(eventParticipation);
			if(ownerId == null)
				continue;

			final String eventId = FLEFRecordHelper.getChildValue(eventParticipation, EventParticipationReader.TAG_EVENT);
			if(eventId == null)
				continue;

			final FLEFRecord event = model.getRecordById(eventId);
			if(event == null)
				continue;

			final NormalizedDate date = extractDate(event, EventReader.TAG_DATE);
			if(date == null)
				continue;

			final GeoCoordinate position = extractPosition(event);
			if(position == null)
				continue;

			final String placeName = extractPlaceName(event);
			final String type = FLEFRecordHelper.getChildValue(event, EventReader.TAG_TYPE);
			final String kind = KIND_EVENT_PREFIX + (type != null? type: "event");

			result.computeIfAbsent(ownerId, k -> new ArrayList<>())
				.add(new GeoAnchor(ownerId, date.jdn(), date.jdn(), position,
					(placeName != null? placeName: StringUtils.EMPTY),
					kind, StringUtils.EMPTY));
		}

		// 2. Attributes: anchors with a real duration.
		addAttributeAnchors(result, IndividualAttributeReader.TYPE);
		addAttributeAnchors(result, GroupAttributeReader.TYPE);

		for(final List<GeoAnchor> list : result.values())
			list.sort(Comparator.comparingLong(GeoAnchor::startJdn));
		return result;
	}

	private void collectPreferredJdn(final Map<String, List<FLEFRecord>> eventsByOwner, final Map<String, Long> jdnByOwner,
			final Map<String, NormalizedDate> dateByOwner){
		for(final Map.Entry<String, List<FLEFRecord>> entry : eventsByOwner.entrySet()){
			final FLEFRecord event = PreferredAssertion.select(entry.getValue(), model);
			final NormalizedDate date = (event != null? extractDate(event, EventReader.TAG_DATE): null);
			if(date != null){
				jdnByOwner.put(entry.getKey(), date.jdn());
				if(dateByOwner != null)
					dateByOwner.put(entry.getKey(), date);
			}
		}
	}

	/**
	 * Scans every event participation once and records, per individual,
	 * the Julian Day Number of the preferred birth and death events. The
	 * values are cached so that consumers (agora, lifespan strip) can
	 * query them in O(1) without rescanning the whole model for every
	 * individual and every timeline tick.
	 * <p>
	 * The scan is performed once at construction time and re-executed on
	 * {@link #rebuild()}, so it is safe to call after the geocoding pass
	 * changes the set of visible anchors. Unlike the anchor list, this
	 * index is built from every event participation, whether or not the
	 * event carries a geographic position.
	 */
	private void buildLifeEventIndex(){
		//built aside and swapped at the end: the readers (another thread) never see a half-filled index
		final Map<String, Long> births = new HashMap<>();
		final Map<String, Long> deaths = new HashMap<>();
		final Map<String, List<FLEFRecord>> birthEvents = new HashMap<>();
		final Map<String, List<FLEFRecord>> deathEvents = new HashMap<>();

		final List<FLEFRecord> eventParticipations =
			PrivacyService.visible(model, model.getRecordsByType(EventParticipationReader.TYPE));

		for(final FLEFRecord ep : eventParticipations){
			final String ownerId = extractParticipantId(ep);
			if(ownerId == null)
				continue;

			//only the one the event is about is born or dies in it: not a mother, an informant, a witness
			if(!EventParticipationReader.isPrincipalRole(FLEFRecordHelper.getChildValue(ep, EventParticipationReader.TAG_ROLE)))
				continue;

			final String eventId = FLEFRecordHelper.getChildValue(ep,
				EventParticipationReader.TAG_EVENT);
			if(eventId == null)
				continue;

			final FLEFRecord event = model.getRecordById(eventId);
			if(event == null)
				continue;

			final String type = FLEFRecordHelper.getChildValue(event, EventReader.TAG_TYPE);
			if(type == null)
				continue;

			final boolean isBirth = EventReader.isTypeBirth(type);
			final boolean isDeath = EventReader.isTypeDeath(type);
			if(!isBirth && !isDeath)
				continue;

			(isBirth? birthEvents: deathEvents).computeIfAbsent(ownerId, k -> new ArrayList<>(1))
				.add(event);
		}
		//"the" birth and "the" death are the preferred ones (the protocol rules), not the earliest
		final Map<String, NormalizedDate> birthDates = new HashMap<>();
		collectPreferredJdn(birthEvents, births, birthDates);
		collectPreferredJdn(deathEvents, deaths, null);
		birthDateByOwner = birthDates;
		birthJdnByOwner = births;
		deathJdnByOwner = deaths;
	}

	private void addAttributeAnchors(final Map<String, List<GeoAnchor>> result, final String recordType){
		final boolean isIndividual = IndividualAttributeReader.TYPE.equalsIgnoreCase(recordType);
		final String ownerTag = (isIndividual? IndividualAttributeReader.TAG_INDIVIDUAL: GroupAttributeReader.TAG_GROUP);
		final List<FLEFRecord> attributes = PrivacyService.visible(model, model.getRecordsByType(recordType));
		for(final FLEFRecord attribute : attributes){
			final String ownerId = extractOwner(attribute, ownerTag);
			if(ownerId == null)
				continue;

			final NormalizedDate from = extractDate(attribute, (isIndividual? IndividualAttributeReader.TAG_VALID_FROM: GroupAttributeReader.TAG_VALID_FROM));
			final NormalizedDate to = extractDate(attribute, (isIndividual? IndividualAttributeReader.TAG_VALID_TO: GroupAttributeReader.TAG_VALID_TO));
			if(from == null && to == null)
				continue;

			final GeoCoordinate position = extractPosition(attribute);
			if(position == null)
				continue;

			final long startJdn = (from != null? from.jdn(): Long.MIN_VALUE);
			final long endJdn = (to != null? to.jdn(): Long.MAX_VALUE);
			final String type = FLEFRecordHelper.getChildValue(attribute, (isIndividual? IndividualAttributeReader.TAG_TYPE: GroupAttributeReader.TAG_TYPE));
			final String value = FLEFRecordHelper.getChildValue(attribute, (isIndividual? IndividualAttributeReader.TAG_VALUE: GroupAttributeReader.TAG_VALUE));
			final String placeName = extractPlaceName(attribute);
			final String kind = "attribute:" + (type != null? type: "attribute");

			result.computeIfAbsent(ownerId, k -> new ArrayList<>())
				.add(new GeoAnchor(ownerId, startJdn, endJdn, position,
					(placeName != null? placeName: StringUtils.EMPTY),
					kind, (value != null? value: StringUtils.EMPTY)));
		}
	}

	private NormalizedDate extractDate(final FLEFRecord parent, final String tag){
		final FLEFRecord dateStruct = FLEFRecordHelper.findChild(parent, tag);
		if(dateStruct == null)
			return null;

		final TemporalSpan span = DateNormalizer.normalize(dateStruct);
		if(span == null)
			return null;

		//"before 1850" and "to 1900" have no start: the end is the date that they give
		return (span.start() != null? span.start(): span.end());
	}

	private GeoCoordinate extractPosition(final FLEFRecord record){
		final String placeId = extractPlaceId(record);
		if(placeId == null)
			return null;

		final PlaceCoordinateResolver.Resolved resolved = placeResolver.resolve(placeId);
		return (resolved != null? resolved.coordinate(): null);
	}

	private String extractPlaceName(final FLEFRecord record){
		final String placeId = extractPlaceId(record);
		if(placeId == null)
			return null;

		final FLEFRecord placeCitation = FLEFRecordHelper.findChild(record, PlaceReader.TYPE);
		if(placeCitation != null){
			final String original = FLEFRecordHelper.getChildValue(placeCitation, PlaceCitationReader.TAG_ASSISTANT_FINDING_IDAL_TEXT);
			if(StringUtils.isNotEmpty(original))
				return original;
		}

		final FLEFRecord place = model.getRecordById(placeId);
		if(place == null)
			return null;

		return PlaceReader.extractPrimaryName(place);
	}

	private static String extractPlaceId(final FLEFRecord record){
		final FLEFRecord placeCitation = FLEFRecordHelper.findChild(record, PlaceReader.TYPE);
		if(placeCitation == null)
			return null;

		final FLEFRecord placeRef = FLEFRecordHelper.findChild(placeCitation, PlaceReader.TYPE);
		return (placeRef != null? placeRef.getValue(): null);
	}

	private static String extractParticipantId(final FLEFRecord eventParticipation){
		return EventParticipationReader.extractParticipantRef(eventParticipation);
	}

	private static String extractOwner(final FLEFRecord record, final String ownerTag){
		final FLEFRecord field = FLEFRecordHelper.findChild(record, ownerTag);
		if(field == null)
			return null;

		final FLEFRecord inner = field.getTheOnlyChild();
		return (inner != null? inner.getValue(): null);
	}


	/* ======================================================================
	 *                          Records
	 * ====================================================================== */

	/**
	 * A position valid over a time interval.
	 *
	 * @param ownerId   the individual or group id
	 * @param startJdn  the start of the validity interval, or {@link Long#MIN_VALUE}
	 * @param endJdn    the end of the validity interval, or {@link Long#MAX_VALUE}
	 * @param position  the geographic position
	 * @param placeName the display name of the place
	 * @param kind      {@code "event:birth"}, {@code "attribute:residence"}, …
	 * @param value     the attribute value, or empty for events
	 */
	public record GeoAnchor(String ownerId, long startJdn, long endJdn, GeoCoordinate position, String placeName,
		String kind, String value){}


}
