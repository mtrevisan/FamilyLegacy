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
package io.github.mtrevisan.familylegacy.importer.gedcom.converters;

import io.github.mtrevisan.familylegacy.importer.gedcom.GEDCOMHelper;
import io.github.mtrevisan.familylegacy.importer.gedcom.GEDCOMImportContext;
import io.github.mtrevisan.familylegacy.importer.gedcom.GEDCOMMapper;
import io.github.mtrevisan.familylegacy.importer.gedcom.GEDCOMNode;
import io.github.mtrevisan.familylegacy.importer.gedcom.GedcomTexts;
import io.github.mtrevisan.familylegacy.importer.gedcom.IDGenerator;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.AgentReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ExtractReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IdentifierReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NameReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RepositoryCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RepositoryReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


/**
 * Converts a GEDCOM SOURCE_RECORD (SOUR) into an FLEF SourceRecord.
 * <p>
 * Handles:
 * <ul>
 *   <li>TITL → title; ABBR → title of type {@code abbreviated}</li>
 *   <li>AUTH → author; DATA.AGNC (the responsible agency) → author</li>
 *   <li>PUBL → publisher (and place and date, when written as "place : publisher, date")</li>
 *   <li>DATA.EVEN.DATE (the period covered) → date; DATA.EVEN.PLAC (the jurisdiction) → place; the events recorded and
 *   DATA.NOTE → notes</li>
 *   <li>TEXT → note</li>
 *   <li>REPO (CALN → identifier call_number of the repository citation, NOTE → remark) → repository; CALN.MEDI → media_type</li>
 *   <li>REFN (TYPE → scheme: ISBN, ISSN, DOI, URL, FHL film, ...; a custom scheme if the TYPE is not known) → identifier of the source</li>
 *   <li>_TYPE (or TYPE) → kind: a known type (or synonym) becomes the kind of the vocabulary, any other short text is kept as a custom kind, a long text
 *   (a description) is kept as a note</li>
 *   <li>OBJE → document</li>
 *   <li>NOTE → note; RESN → privacy; CHAN → audit</li>
 * </ul>
 * RIN has no counterpart.
 * <p>
 * Repositories and multimedia records must be converted before.
 */
public class SourceConverter {

	/** A note that is only a box and its number ('busta 48/2'): where the source is found, not a note. */
	private static final Pattern SHELF_MARK_NOTE = Pattern.compile("^busta\\s+[\\p{L}\\d]+(?:\\s*/\\s*[\\p{L}\\d]+)*$", Pattern.CASE_INSENSITIVE);

	/** A publication over some years (e.g. "1992-1993", "1992-93"). */
	private static final Pattern YEAR_RANGE = Pattern.compile("^(\\d{3,4})\\s*[-–]\\s*(\\d{1,4})$");
	/** The mark of a copyright or phonogram date (e.g. "c1992", "©1992", "cop. 1992", "p1992"). */
	private static final Pattern COPYRIGHT_MARK = Pattern.compile("^(?:©|℗|cop\\.?|copyright|c|p)\\s*(?=\\d)",
		Pattern.CASE_INSENSITIVE);

	private final FLEFModel model;
	private final Map<String, GEDCOMNode> noteRawMap;
	private final Map<String, FLEFRecord> sourceMap;
	private final PlaceCache placeCache;
	/** The pages (the places within the source) the citations give, by the id of the source cited. */
	private Map<String, Set<String>> citedPages = Map.of();

	/**
	 * Constructor.
	 *
	 * @param model         the FLEF model
	 * @param sourceMap     map of source IDs to FLEF records
	 */
	public SourceConverter(FLEFModel model,
		Map<String, GEDCOMNode> noteRawMap,
		Map<String, FLEFRecord> sourceMap,
		PlaceCache placeCache){
		this.model = model;
		this.noteRawMap = noteRawMap;
		this.sourceMap = sourceMap;
		this.placeCache = placeCache;
	}

	/** What a publication says: where, by whom, and when the source was published (each one may be missing). */
	private record Publication(String place, String publisher, String date){}

	/**
	 * A note of the source that is only a date is the date the source was created (published); one that is "place : date" (or
	 * "date : place") gives its place and its date, and one that is "place : publisher, date", as the catalogues write the
	 * publication, gives its publisher too (see {@link #parsePublication(String, boolean)}).
	 * Nothing is done if the note says anything else, or the source has already a date (or a place), or another publisher.
	 *
	 * @return	Whether the note was used (and so it is not a note of the source any more).
	 */
	private boolean consumeDateAndPlace(final FLEFRecord source, final GEDCOMNode noteNode){
		final String noteId = GEDCOMHelper.pointer(noteNode.getValue());
		final String text = StringUtils.trimToNull(GEDCOMHelper.extractFullText(noteId != null && noteRawMap != null
			? noteRawMap.get(noteId): noteNode));
		final Publication publication = parsePublication(text, false);
		return (publication != null && applyPublication(source, publication, noteNode.getLevel()));
	}

	/**
	 * The publication facts of the source (PUBL): written as the catalogues do, "place : publisher, date" (e.g.
	 * {@code Treviso : Canova, 1992}), they give the place, the publisher and the date of the source; otherwise, or if the source
	 * has already a date or a place, the whole text is the publisher.
	 */
	private void attachPublication(final FLEFRecord source, final String text, final int level){
		final Publication publication = parsePublication(text, true);
		if(publication == null || !applyPublication(source, publication, level))
			source.addChild(FLEFRecord.createChildWithTagAndValue(SourceReader.TAG_PUBLISHER, text));
	}

	/**
	 * Turns each REFN of the source (a user reference number, with a TYPE that says what it is) into an identifier of the source: the
	 * scheme is the one of the vocabulary that the TYPE names (ISBN, ISSN, DOI, URL, FHL film, ...), or the one the value tells when there is
	 * no TYPE (a valid ISBN, a DOI, a URL). What cannot be mapped safely is kept with a custom scheme: the TYPE as written, or {@code REFN}.
	 * <p>
	 * A REFN that has more than its TYPE below (a note, ...) is not converted, so that nothing is lost: it stays a note, as the other
	 * identifiers of the file.
	 * </p>
	 *
	 * @param converted	Receives the nodes that became an identifier.
	 */
	private static void convertReferenceNumbers(final FLEFRecord source, final GEDCOMNode sourNode, final Set<GEDCOMNode> converted){
		final Set<String> written = new HashSet<>(0);
		for(final GEDCOMNode refnNode : GEDCOMHelper.findChildren(sourNode, GEDCOMMapper.TAG_REFERENCE_NUMBER)){
			final String value = StringUtils.trimToNull(GEDCOMHelper.extractFullText(refnNode));
			if(value == null || refnNode.getChildren().stream().anyMatch(child -> !GEDCOMMapper.TAG_TYPE.equals(child.getTag())))
				continue;

			final String type = StringUtils.trimToNull(GEDCOMHelper.findFirstValue(refnNode, GEDCOMMapper.TAG_TYPE));
			String scheme = IdentifierReader.schemeOfLabel(type);
			if(scheme == null && type == null)
				scheme = IdentifierReader.inferScheme(value);
			if(scheme == null)
				scheme = (type != null? type: GEDCOMMapper.TAG_REFERENCE_NUMBER);

			converted.add(refnNode);
			if(written.add(IdentifierReader.normalizedKey(scheme, value)))
				source.addChild(IdentifierReader.create(scheme, value));
		}
	}

	private static Publication parsePublication(final String text, final boolean publicationField){
		if(StringUtils.isBlank(text))
			return null;

		final String onlyDate = publicationDate(text);
		if(onlyDate != null)
			return new Publication(null, null, onlyDate);

		final int colon = text.indexOf(':');
		if(colon < 0){
			//"publisher, date"
			final Publication publisherAndDate = (publicationField? publisherAndDate(null, text): null);
			return (publisherAndDate != null && publisherAndDate.date() != null? publisherAndDate: null);
		}
		if(colon == 0 || colon != text.lastIndexOf(':'))
			return null;

		final String before = StringUtils.trimToNull(text.substring(0, colon));
		final String after = StringUtils.trimToNull(text.substring(colon + 1));
		if(before == null || after == null)
			return null;

		final String afterDate = publicationDate(after);
		final String beforeDate = publicationDate(before);
		if(afterDate != null && beforeDate == null)
			return new Publication(before, null, afterDate);
		if(beforeDate != null)
			return (afterDate == null? new Publication(after, null, beforeDate): null);

		//"place : publisher, date"
		final Publication publisherAndDate = publisherAndDate(before, after);
		if(publisherAndDate != null && publisherAndDate.date() != null)
			return publisherAndDate;
		//"place : publisher"
		return (publicationField? new Publication(before, after, null): null);
	}

	/** "publisher, date" (the date after the last comma), at the given place; {@code null} if the text is not written so. */
	private static Publication publisherAndDate(final String place, final String text){
		final int comma = text.lastIndexOf(',');
		if(comma < 1)
			return null;

		final String publisher = StringUtils.trimToNull(text.substring(0, comma));
		final String date = publicationDate(text.substring(comma + 1));
		return (publisher != null && date != null && publicationDate(publisher) == null
			? new Publication(place, publisher, date)
			: null);
	}

	/**
	 * Gives the source the place, the publisher and the date of a publication, if it has none of them already (the same publisher
	 * is not a conflict).
	 *
	 * @return	Whether the publication was given to the source.
	 */
	private boolean applyPublication(final FLEFRecord source, final Publication publication, final int level){
		if(publication.date() != null && !hasNoChild(source, SourceReader.TAG_DATE)
				|| publication.place() != null && !hasNoChild(source, SourceReader.TAG_PLACE))
			return false;

		final String existingPublisher = FLEFRecordHelper.getChildValue(source, SourceReader.TAG_PUBLISHER);
		if(publication.publisher() != null && existingPublisher != null && !existingPublisher.equalsIgnoreCase(publication.publisher()))
			return false;

		if(publication.publisher() != null && existingPublisher == null)
			source.addChild(FLEFRecord.createChildWithTagAndValue(SourceReader.TAG_PUBLISHER, publication.publisher()));
		if(publication.date() != null)
			GEDCOMRecordBuilder.attachDate(source, SourceReader.TAG_DATE, publication.date());
		if(publication.place() != null)
			GEDCOMRecordBuilder.attachPlaceCitation(source, model, new GEDCOMNode(level, GEDCOMMapper.TAG_PLACE, publication.place()), null,
				noteRawMap, placeCache);
		return true;
	}

	private static boolean hasNoChild(final FLEFRecord record, final String tag){
		return record.getChildren().stream()
			.noneMatch(child -> tag.equals(child.getTag()));
	}

	/**
	 * The date of a publication, as GEDCOM writes it, from the way the catalogues write it: a final period is dropped
	 * ({@code 1992.}), a date supplied by the cataloguer is in brackets ({@code [1992]}, {@code [1992?]}), a copyright or phonogram
	 * date has its mark ({@code c1992}, {@code ©1992}, {@code cop. 1992}, {@code p1992}), and a publication over some years is a
	 * range ({@code 1992-1993}, {@code 1992-93}).
	 *
	 * @param text	The text.
	 * @return	The date, or {@code null} if the text is not a date.
	 */
	private static String publicationDate(final String text){
		String date = StringUtils.trimToNull(Strings.CS.removeEnd(StringUtils.trimToEmpty(text), "."));
		if(date == null)
			return null;

		if(date.length() > 2 && date.charAt(0) == '[' && date.charAt(date.length() - 1) == ']')
			date = date.substring(1, date.length() - 1)
				.trim();
		date = COPYRIGHT_MARK.matcher(date)
			.replaceFirst(StringUtils.EMPTY);
		final Matcher range = YEAR_RANGE.matcher(date);
		if(range.matches()){
			final String start = range.group(1);
			String end = range.group(2);
			//the end may be written with its last digits only
			if(end.length() < start.length())
				end = start.substring(0, start.length() - end.length()) + end;
			date = "FROM " + start + " TO " + end;
		}
		return (isDate(date)? date: null);
	}

	/** Whether the text is a GEDCOM date: it is understood as such and has a year (a bare small number is not one). */
	private static boolean isDate(final String text){
		int run = 0;
		boolean year = false;
		for(int i = 0, length = text.length(); i < length; i ++){
			run = (Character.isDigit(text.charAt(i))? run + 1: 0);
			year |= (run >= 3);
		}
		return (year && GEDCOMDateConverter.buildDateStructure(SourceReader.TAG_DATE, text) != null);
	}

	/** A note that is only a box and its number is the call number of the source in its repository (or of the source, if it has none). */
	private boolean consumeShelfMark(final FLEFRecord source, final GEDCOMNode noteNode, final List<FLEFRecord> repositoryCitations){
		final String noteId = GEDCOMHelper.pointer(noteNode.getValue());
		final String text = StringUtils.trimToNull(GEDCOMHelper.extractFullText(noteId != null && noteRawMap != null? noteRawMap.get(noteId): noteNode));
		if(text == null || !SHELF_MARK_NOTE.matcher(text).matches())
			return false;

		if(!IdentifierReader.addCallNumber(repositoryCitations, text))
			source.addChild(IdentifierReader.create(IdentifierReader.ENUM_SCHEME_CALL_NUMBER, text));
		return true;
	}

	/**
	 * Gives the pages the citations of each source have (PAGE): an abbreviation (ABBR) equal to one of them is a shelf mark, not a title.
	 *
	 * @param citedPages	the pages, by the id of the source
	 */
	public void setCitedPages(final Map<String, Set<String>> citedPages){
		this.citedPages = citedPages;
	}

	/**
	 * Converts a GEDCOM SOUR node into an FLEF SourceRecord.
	 *
	 * @param sourNode the GEDCOM node with tag "SOUR"
	 */
	public void convert(GEDCOMNode sourNode){
		String xref = sourNode.getXrefId();
		if(xref == null){
			GEDCOMImportContext.discardUnidentified(sourNode);
			return;
		}

		IDGenerator.registerExistingId(xref);

		FLEFRecord source = FLEFRecord.createMainRecord(xref, SourceReader.TYPE);
		sourceMap.put(xref, source);
		GEDCOMImportContext.setRecord(xref);

		// ---- 1. TITL and ABBR (title+) ----
		final String title = StringUtils.trimToNull(GEDCOMHelper.extractFullText(GEDCOMHelper.findFirstChild(sourNode, GEDCOMMapper.TAG_TITLE)));
		final String abbreviation = GEDCOMHelper.findFirstValue(sourNode, GEDCOMMapper.TAG_ABBREVIATION);
		if(title != null)
			source.addChild(FLEFRecord.createChildWithTag(SourceReader.TAG_TITLE)
				.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_VALUE, title)));
		//the abbreviation that is also the page of the citations ('busta 48/2') is the place where the source is kept, not a name
		final boolean shelfMark = (abbreviation != null && title != null
			&& citedPages.getOrDefault(xref, Set.of()).contains(StringUtils.lowerCase(abbreviation.trim())));
		if(abbreviation != null && !shelfMark)
			source.addChild(FLEFRecord.createChildWithTag(SourceReader.TAG_TITLE)
				.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_TYPE, NameReader.ENUM_TYPE_ABBREVIATED))
				.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_VALUE, abbreviation)));
		if(title == null && abbreviation == null)
			source.addChild(FLEFRecord.createChildWithTag(SourceReader.TAG_TITLE)
				.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_VALUE, GedcomTexts.tf("text.source_placeholder", xref))));

		// ---- 2. AUTH (author), DATA.AGNC (responsible agency) ----
		final GEDCOMNode dataNode = GEDCOMHelper.findFirstChild(sourNode, GEDCOMMapper.TAG_DATA);
		final String author = StringUtils.trimToNull(GEDCOMHelper.extractFullText(GEDCOMHelper.findFirstChild(sourNode, GEDCOMMapper.TAG_AUTHOR)));
		if(author != null)
			source.addChild(FLEFRecord.createChildWithTag(SourceReader.TAG_AUTHOR)
				.addChild(FLEFRecord.createChildWithTagAndValue(AgentReader.TAG_TEXT, author)));
		final String agency = GEDCOMHelper.findFirstValue(dataNode, GEDCOMMapper.TAG_AGENCY);
		if(agency != null)
			source.addChild(FLEFRecord.createChildWithTag(SourceReader.TAG_AUTHOR)
				.addChild(FLEFRecord.createChildWithTagAndValue(AgentReader.TAG_TEXT, agency)));

		// ---- 3. PUBL (publication facts) ----
		final String publication = StringUtils.trimToNull(GEDCOMHelper.extractFullText(GEDCOMHelper.findFirstChild(sourNode,
			GEDCOMMapper.TAG_PUBLICATION)));
		if(publication != null)
			attachPublication(source, publication, sourNode.getLevel() + 1);

		// ---- 4. DATA.EVEN (events recorded, with the period covered and the jurisdiction) ----
		final List<String> eventsRecorded = new ArrayList<>();
		final Set<String> coveredEventTypes = new HashSet<>();
		final List<GEDCOMNode> evenNodes = GEDCOMHelper.findChildren(dataNode, GEDCOMMapper.TAG_GENERIC_EVENT);
		//with more than one entry the date and the place of each one are in the note (the first ones are also the date and the place of
		//the source), to tell which entry they belong to
		final boolean severalEntries = (evenNodes.size() > 1);
		for(GEDCOMNode evenNode : evenNodes){
			final StringBuilder sb = new StringBuilder(Objects.toString(StringUtils.trimToNull(evenNode.getValue()),
				"?"));
			final String period = GEDCOMHelper.findFirstValue(evenNode, GEDCOMMapper.TAG_DATE);
			final GEDCOMNode placNode = GEDCOMHelper.findFirstChild(evenNode, GEDCOMMapper.TAG_PLACE);
			final boolean dateFree = source.getChildren().stream()
				.noneMatch(child -> SourceReader.TAG_DATE.equals(child.getTag()));
			if(dateFree)
				GEDCOMRecordBuilder.attachDate(source, SourceReader.TAG_DATE, period);
			if(period != null && (!dateFree || severalEntries))
				sb.append(", ").append(period);
			if(placNode != null && StringUtils.isNotBlank(placNode.getValue())){
				final boolean placeFree = source.getChildren().stream()
					.noneMatch(child -> SourceReader.TAG_PLACE.equals(child.getTag()));
				if(placeFree)
					GEDCOMRecordBuilder.attachPlaceCitation(source, model, placNode, null, noteRawMap, placeCache);
				if(!placeFree || severalEntries)
					sb.append(", ").append(placNode.getValue().trim());
			}
			eventsRecorded.add(sb.toString());
			coveredEventTypes.addAll(GEDCOMRecordBuilder.mapEventTypes(evenNode.getValue()));
		}

		GEDCOMRecordBuilder.registerSourceEventTypes(xref, coveredEventTypes);

		// ---- 4b. _TYPE: what the source is (its kind) ----
		final Set<String> consumedTags = new HashSet<>(GEDCOMMapper.SOURCE_CONSUMED_TAGS);
		for(final String typeTag : List.of(GEDCOMMapper.TAG_SOURCE_TYPE, GEDCOMMapper.TAG_TYPE)){
			final GEDCOMNode typeNode = GEDCOMHelper.findFirstChild(sourNode, typeTag);
			final String kind = (typeNode != null? GEDCOMMapper.mapSourceKind(typeNode.getValue()): null);
			if(kind != null && FLEFRecordHelper.findChild(source, SourceReader.TAG_KIND) == null){
				source.addChild(FLEFRecord.createChildWithTagAndValue(SourceReader.TAG_KIND, kind));
				consumedTags.add(typeTag);
			}
		}

		// ---- 4c. REFN: the identifiers of the source itself (ISBN, DOI, ...) ----
		final Set<GEDCOMNode> convertedIdentifiers = Collections.newSetFromMap(new IdentityHashMap<>());
		convertReferenceNumbers(source, sourNode, convertedIdentifiers);

		// ---- 5. REPO (repository citation) with CALN, MEDI, NOTE ----
		String mediaType = null;
		final List<FLEFRecord> repositoryCitations = new ArrayList<>();
		for(GEDCOMNode repoNode : GEDCOMHelper.findChildren(sourNode, GEDCOMMapper.TAG_REPOSITORY)){
			String repositoryId = GEDCOMHelper.pointer(repoNode.getValue());
			if(repositoryId == null || !model.hasRecord(repositoryId)){
				// a repository not recorded (or described in the citation itself)
				final String description = (repositoryId == null? StringUtils.trimToNull(repoNode.getValue()): null);
				repositoryId = (repositoryId != null? repositoryId: IDGenerator.nextId(RepositoryReader.ID_PREFIX));
				model.addRecord(FLEFRecord.createMainRecord(repositoryId, RepositoryReader.TYPE)
					.addChild(FLEFRecord.createChildWithTag(RepositoryReader.TAG_NAME)
						.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_VALUE,
							(description != null? description: GedcomTexts.tf("text.repository_placeholder", repositoryId)))))
					.addChild(AuditBuilder.build(sourNode)));
			}
			final FLEFRecord repositoryCitation = FLEFRecord.createChildWithTag(SourceReader.TAG_REPOSITORY)
				.addChild(FLEFRecord.createChildWithTagAndValue(RepositoryCitationReader.TAG_REPOSITORY, repositoryId));

			// 5a. CALN (call number) with optional MEDI: the call number says where the source is found in the repository, it is not a
			//position inside the source: it is an identifier of the citation, and the locator stays free for the page, the folio, ...
			final List<String> callNumbers = new ArrayList<>();
			for(GEDCOMNode calnNode : GEDCOMHelper.findChildren(repoNode, GEDCOMMapper.TAG_CALL_NUMBER)){
				final String callNumber = StringUtils.trimToNull(calnNode.getValue());
				if(callNumber != null && !callNumbers.contains(callNumber))
					callNumbers.add(callNumber);
				final String media = GEDCOMHelper.findFirstValue(calnNode, GEDCOMMapper.TAG_MEDIA_TYPE);
				if(mediaType == null && media != null)
					mediaType = GEDCOMMapper.mapMediaType(media);
			}
			for(final String callNumber : callNumbers)
				repositoryCitation.addChild(IdentifierReader.create(IdentifierReader.ENUM_SCHEME_CALL_NUMBER, callNumber));

			// 5b. NOTE inside REPO
			for(GEDCOMNode noteNode : GEDCOMHelper.findChildren(repoNode, GEDCOMMapper.TAG_NOTE)){
				final String noteId = GEDCOMHelper.pointer(noteNode.getValue());
				final String text = GEDCOMHelper.extractFullText(noteId != null && noteRawMap != null? noteRawMap.get(noteId): noteNode);
				if(StringUtils.isNotBlank(text))
					repositoryCitation.addChild(FLEFRecord.createChildWithTagAndValue(RepositoryCitationReader.TAG_REMARK, text.trim()));
			}

			repositoryCitations.add(repositoryCitation);
		}
		mediaType = GEDCOMMapper.toTypeToken(mediaType);
		if(mediaType != null)
			source.addChild(FLEFRecord.createChildWithTagAndValue(SourceReader.TAG_MEDIA_TYPE, mediaType));
		//(the place where the source is found goes in its repository, or in the source itself if it has none)
		if(shelfMark && !IdentifierReader.addCallNumber(repositoryCitations, abbreviation.trim()))
			source.addChild(IdentifierReader.create(IdentifierReader.ENUM_SCHEME_CALL_NUMBER, abbreviation.trim()));
		for(final FLEFRecord repositoryCitation : repositoryCitations)
			source.addChild(repositoryCitation);

		// ---- 6. Multimedia (OBJE) ----
		for(GEDCOMNode multimediaLinkNode : GEDCOMHelper.findChildren(sourNode, GEDCOMMapper.TAG_MULTIMEDIA)){
			GEDCOMRecordBuilder.attachMultimediaLink(source, model, multimediaLinkNode, noteRawMap);
		}

		// ---- 7. Notes (NOTE, DATA.NOTE, events recorded, TEXT) – inline structs ----
		//a note that is only a date, or "place : date", is the date (and the place) the source was created; the date may be written
		//in a way GEDCOM does not know (e.g. "15 gennaio 1953"): the parsers of the calendars read it
		final List<GEDCOMNode> noteNodes = new ArrayList<>(GEDCOMHelper.findChildren(sourNode, GEDCOMMapper.TAG_NOTE));
		noteNodes.addAll(GEDCOMHelper.findChildren(dataNode, GEDCOMMapper.TAG_NOTE));
		for(final GEDCOMNode noteNode : noteNodes)
			if(consumeShelfMark(source, noteNode, repositoryCitations)){
				//(a call number)
			}
			else if(!consumeDateAndPlace(source, noteNode))
				GEDCOMRecordBuilder.attachNote(source, model, noteNode, noteRawMap);
		if(!eventsRecorded.isEmpty())
			source.addChild(NoteBuilder.createNoteStruct(GedcomTexts.t("title.events_recorded"), String.join(StringUtils.LF, eventsRecorded), dataNode));

		// ---- What has no field in FLEF is kept as notes ----
		KeptNotes.keepIdentifiers(source, sourNode, StringUtils.EMPTY, sourNode, convertedIdentifiers::contains);
		KeptNotes.keepUnmapped(source, sourNode, consumedTags, StringUtils.EMPTY, sourNode);

		// ---- Privacy (RESN) ----
		GEDCOMRecordBuilder.attachRestriction(source, sourNode);

		// ---- Audit ----
		source.addChild(AuditBuilder.build(sourNode));

		model.addRecord(source);

		// ---- Text from source (TEXT): a verbatim extract of the source ----
		for(final GEDCOMNode textNode : GEDCOMHelper.findChildren(sourNode, GEDCOMMapper.TAG_TEXT))
			addTextExtract(source.getId(), textNode, sourNode);
	}

	/**
	 * The text of a source (a verbatim copy of what it says) is an extract of the source, that the citations of the source can
	 * reference.
	 */
	private void addTextExtract(final String sourceId, final GEDCOMNode textNode, final GEDCOMNode sourNode){
		final String text = GEDCOMHelper.extractFullText(textNode);
		if(StringUtils.isBlank(text))
			return;

		final FLEFRecord extract = FLEFRecord.createMainRecord(IDGenerator.nextId(ExtractReader.ID_PREFIX), ExtractReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_SOURCE, sourceId))
			.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_TEXT, text.trim()))
			.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_TYPE, ExtractReader.ENUM_TYPE_VERBATIM));
		// GEDCOM 7 states the language of the text
		final String locale = GEDCOMHelper.findFirstValue(textNode, GEDCOMMapper.TAG_LANGUAGE);
		if(locale != null)
			extract.addChild(FLEFRecord.createChildWithTagAndValue(ExtractReader.TAG_LOCALE, locale));
		extract.addChild(AuditBuilder.build(sourNode));
		model.addRecord(extract);
	}

}
