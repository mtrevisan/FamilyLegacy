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
package io.github.mtrevisan.familylegacy.exporter.gramps;

import io.github.mtrevisan.familylegacy.exporter.ExportCategory;
import io.github.mtrevisan.familylegacy.exporter.ExportDate;
import io.github.mtrevisan.familylegacy.exporter.ExportOptions;
import io.github.mtrevisan.familylegacy.exporter.ExportReport;
import io.github.mtrevisan.familylegacy.exporter.ExportView;
import io.github.mtrevisan.familylegacy.exporter.FamilyNames;
import io.github.mtrevisan.familylegacy.exporter.FileExporter;
import io.github.mtrevisan.familylegacy.exporter.SourceLevel;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.ContactReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EvidenceQualifiersReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ExtractReader;
import io.github.mtrevisan.familylegacy.io.model.readers.GeoCoordinate;
import io.github.mtrevisan.familylegacy.io.model.readers.GroupAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.GroupReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.MediaReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NameReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NoteReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceRelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PreferredSex;
import io.github.mtrevisan.familylegacy.io.model.readers.PrivacyReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RepositoryReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


/** Builds the Gramps XML of a model (version 1.7.2): the sections are collected apart and joined in the order of the DTD. */
final class GrampsExport implements Closeable{

	private static final String NAMESPACE = "http://gramps-project.org/xml/1.7.2/";
	/** The values of the confidence of a citation: primary information, secondary one, and any other that was assessed. */
	private static final String CONFIDENCE_PRIMARY = "3";
	private static final String CONFIDENCE_SECONDARY = "2";
	private static final String CONFIDENCE_OTHER = "1";
	private static final String GENDER_MALE = "M";
	private static final String GENDER_FEMALE = "F";
	private static final String GENDER_UNKNOWN = "U";
	private static final Map<String, String> EVENT_TYPES = Map.ofEntries(
		Map.entry(EventReader.ENUM_TYPE_BIRTH, "Birth"), Map.entry(EventReader.ENUM_TYPE_DEATH, "Death"),
		Map.entry(EventReader.ENUM_TYPE_BURIAL, "Burial"), Map.entry(EventReader.ENUM_TYPE_CREMATION, "Cremation"),
		Map.entry(EventReader.ENUM_TYPE_ADOPTION, "Adopted"), Map.entry("baptism", "Baptism"), Map.entry("christening", "Christening"),
		Map.entry("bar_mitzvah", "Bar Mitzvah"), Map.entry("bat_mitzvah", "Bas Mitzvah"), Map.entry("blessing", "Blessing"),
		Map.entry("adult_christening", "Adult Christening"), Map.entry("confirmation", "Confirmation"),
		Map.entry("first_communion", "First Communion"), Map.entry("ordination", "Ordination"),
		Map.entry(EventReader.ENUM_TYPE_NATURALIZATION, "Naturalization"), Map.entry(EventReader.ENUM_TYPE_EMIGRATION, "Emigration"),
		Map.entry(EventReader.ENUM_TYPE_IMMIGRATION, "Immigration"), Map.entry(EventReader.ENUM_TYPE_CENSUS, "Census"),
		Map.entry(EventReader.ENUM_TYPE_PROBATE, "Probate"), Map.entry(EventReader.ENUM_TYPE_WILL, "Will"),
		Map.entry(EventReader.ENUM_TYPE_GRADUATION, "Graduation"), Map.entry(EventReader.ENUM_TYPE_RETIREMENT, "Retirement"),
		Map.entry(EventReader.ENUM_TYPE_MARRIAGE, "Marriage"), Map.entry(EventReader.ENUM_TYPE_DIVORCE, "Divorce"),
		Map.entry(EventReader.ENUM_TYPE_DIVORCE_FILED, "Divorce Filing"), Map.entry(EventReader.ENUM_TYPE_ANNULMENT, "Annulment"),
		Map.entry(EventReader.ENUM_TYPE_ENGAGEMENT, "Engagement"), Map.entry(EventReader.ENUM_TYPE_MARRIAGE_BANN, "Marriage Banns"),
		Map.entry(EventReader.ENUM_TYPE_MARRIAGE_CONTRACT, "Marriage Contract"), Map.entry(EventReader.ENUM_TYPE_MARRIAGE_LICENSE, "Marriage License"),
		Map.entry(EventReader.ENUM_TYPE_MARRIAGE_SETTLEMENT, "Marriage Settlement"));
	/** The attributes that Gramps keeps as events (it has no attribute for them). */
	private static final Map<String, String> ATTRIBUTE_EVENTS = Map.ofEntries(
		Map.entry(IndividualAttributeReader.ENUM_TYPE_OCCUPATION, "Occupation"), Map.entry(IndividualAttributeReader.ENUM_TYPE_RESIDENCE, "Residence"),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_EDUCATION, "Education"), Map.entry(IndividualAttributeReader.ENUM_TYPE_RELIGION, "Religion"),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_NATIONALITY, "Nationality"), Map.entry(IndividualAttributeReader.ENUM_TYPE_CITIZENSHIP, "Nationality"),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_POSSESSION, "Property"), Map.entry(IndividualAttributeReader.ENUM_TYPE_TITLE, "Nobility Title"));
	private static final Map<String, String> ATTRIBUTE_TYPES = Map.ofEntries(
		Map.entry(IndividualAttributeReader.ENUM_TYPE_CASTE, "Caste"), Map.entry(IndividualAttributeReader.ENUM_TYPE_CHARACTERISTIC, "Description"),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_NATIONAL_ID, "Identification Number"),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_CHILDREN_COUNT, "Number of Children"),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_MARRIAGES_COUNT, "Number of Marriages"));
	/** The attributes that Gramps has as events too, when they have a date or a place. */
	private static final Map<String, String> ATTRIBUTE_EVENT_TYPES = Map.of(
		IndividualAttributeReader.ENUM_TYPE_CASTE, "Caste", IndividualAttributeReader.ENUM_TYPE_CHARACTERISTIC, "Physical Description",
		IndividualAttributeReader.ENUM_TYPE_NATIONAL_ID, "Identification Number", IndividualAttributeReader.ENUM_TYPE_CHILDREN_COUNT, "Number of Children",
		IndividualAttributeReader.ENUM_TYPE_MARRIAGES_COUNT, "Number of Marriages");
	private static final Map<String, String> PLACE_TYPES = Map.ofEntries(
		Map.entry(PlaceReader.ENUM_TYPE_ADDRESS, "Address"), Map.entry(PlaceReader.ENUM_TYPE_BUILDING, "Building"),
		Map.entry(PlaceReader.ENUM_TYPE_STREET, "Street"), Map.entry(PlaceReader.ENUM_TYPE_HAMLET, "Hamlet"),
		Map.entry(PlaceReader.ENUM_TYPE_VILLAGE, "Village"), Map.entry(PlaceReader.ENUM_TYPE_TOWN, "Town"),
		Map.entry(PlaceReader.ENUM_TYPE_MUNICIPALITY, "Municipality"), Map.entry(PlaceReader.ENUM_TYPE_CITY, "City"),
		Map.entry(PlaceReader.ENUM_TYPE_COUNTY, "County"), Map.entry(PlaceReader.ENUM_TYPE_PROVINCE, "Province"),
		Map.entry(PlaceReader.ENUM_TYPE_DEPARTMENT, "Department"), Map.entry(PlaceReader.ENUM_TYPE_DISTRICT, "District"),
		Map.entry(PlaceReader.ENUM_TYPE_REGION, "Region"), Map.entry(PlaceReader.ENUM_TYPE_COUNTRY, "Country"),
		Map.entry(PlaceReader.ENUM_TYPE_PARISH, "Parish"));
	private static final Map<String, String> CALENDARS = Map.of(ExportDate.CALENDAR_JULIAN, "Julian", ExportDate.CALENDAR_HEBREW, "Hebrew",
		ExportDate.CALENDAR_FRENCH, "French Republican", ExportDate.CALENDAR_ISLAMIC, "Islamic", ExportDate.CALENDAR_PERSIAN, "Persian",
		ExportDate.CALENDAR_SWEDISH, "Swedish");
	/** The new-year rule of Gramps that each year-start style of FLEF says. */
	private static final Map<String, String> NEW_YEAR_RULES = Map.of(DateReader.ENUM_CALENDAR_VENETAN, "Mar1", DateReader.ENUM_CALENDAR_PISAN, "Mar25",
		DateReader.ENUM_CALENDAR_BYZANTINE_STYLE, "Sep1", DateReader.ENUM_CALENDAR_NATIVITY, "Dec25", DateReader.ENUM_CALENDAR_EASTER_STYLE, "Easter");
	/** The first day of the Gregorian calendar, as {@code yyyymmdd}: the days before are Julian. */
	private static final int GREGORIAN_START = 15821015;
	private static final Set<String> SURNAME_PARTS = Set.of("family", "patronymic", "matronymic", "toponymic", "occupational", "lineage", "house",
		"clan", "tribal", "caste");
	/** The derivation of a surname that the type of the name part says. */
	private static final Map<String, String> SURNAME_DERIVATIONS = Map.of("patronymic", "Patronymic", "matronymic", "Matronymic",
		"toponymic", "Location", "occupational", "Occupation", "lineage", "Feudal");
	/** The bold, the italic and the link of a Markdown text. */
	private static final Pattern MARKUP = Pattern.compile("\\*\\*(.+?)\\*\\*|\\*(.+?)\\*|\\[([^\\]]*)\\]\\(([^)]*)\\)", Pattern.DOTALL);
	/** The size of an image that cannot be read. */
	private static final int[] NO_SIZE = new int[0];
	private static final Pattern RECORD_LINK = Pattern.compile("\\[([^\\]]*)\\]\\(flef:[^)\\s]+\\)");
	private static final Pattern INVALID_XML = Pattern.compile("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\uFFFE\\uFFFF\\uD800-\\uDFFF]");


	private final FLEFModel model;
	private final ExportView view;
	private final ExportReport report;
	private final ExportOptions options;
	private final FileExporter.ProgressListener progress;
	private final boolean withSources;

	//(the sections are kept in temporary files once they are long: at 50k people they are hundreds of MB)
	private final SectionBuffer events = new SectionBuffer();
	private final SectionBuffer people = new SectionBuffer();
	private final SectionBuffer families = new SectionBuffer();
	private final SectionBuffer citations = new SectionBuffer();
	private final SectionBuffer sources = new SectionBuffer();
	private final SectionBuffer places = new SectionBuffer();
	private final SectionBuffer objects = new SectionBuffer();
	private final SectionBuffer repositories = new SectionBuffer();
	private final SectionBuffer notes = new SectionBuffer();
	private final StringBuilder header = new StringBuilder();

	private final Map<String, String> individualH = new LinkedHashMap<>();
	private final Map<ExportView.Family, String> familyH = new LinkedHashMap<>();
	private final Map<String, String> sourceH = new LinkedHashMap<>();
	private final Map<String, String> repositoryH = new LinkedHashMap<>();
	private final Map<String, String> mediaH = new LinkedHashMap<>();
	private final Map<String, String> placeH = new HashMap<>();
	private final Map<String, String> eventH = new HashMap<>();
	private final Map<String, String> citationH = new HashMap<>();
	private final Map<String, List<FLEFRecord>> placeParents = new HashMap<>();
	private final Map<String, Integer> lost = new LinkedHashMap<>();
	private int eventCount;
	private int citationCount;
	private int noteCount;
	private int placeCount;
	private final Map<String, int[]> imageSizes = new HashMap<>();
	private Map<String, List<FLEFRecord>> associates;
	private Map<String, List<FLEFRecord>> groupAttributes;
	private int associatesWritten;


	GrampsExport(final FLEFModel model, final ExportOptions options, final FileExporter.ProgressListener progress){
		this.model = model;
		this.options = options;
		this.progress = progress;
		view = ExportView.of(model, false);
		report = new ExportReport(model);
		withSources = (options.sources() != SourceLevel.NONE);
	}


	/** Writes the whole document (available after {@link #write()}) straight to the writer, with no copy of it in memory. */
	void writeTo(final Writer out) throws IOException{
		out.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		out.write("<database xmlns=\"" + NAMESPACE + "\">\n");
		out.append(header);
		section(out, "events", events);
		section(out, "people", people);
		section(out, "families", families);
		section(out, "citations", citations);
		section(out, "sources", sources);
		section(out, "places", places);
		section(out, "objects", objects);
		section(out, "repositories", repositories);
		section(out, "notes", notes);
		out.write("</database>\n");
	}

	private static void section(final Writer out, final String name, final SectionBuffer content) throws IOException{
		if(content.isEmpty())
			return;

		out.write("<" + name + ">\n");
		content.copyTo(out);
		out.write("</" + name + ">\n");
	}

	/** Deletes the temporary files of the sections. */
	@Override
	public void close() throws IOException{
		IOException failure = null;
		for(final SectionBuffer section : List.of(events, people, families, citations, sources, places, objects, repositories, notes)){
			try{
				section.close();
			}
			catch(final IOException e){
				failure = e;
			}
		}
		if(failure != null)
			throw failure;
	}

	ExportReport write() throws IOException{
		assignHandles();
		for(final FLEFRecord relationship : model.getRecordsByType(PlaceRelationshipReader.TYPE)){
			final String type = PlaceRelationshipReader.extractType(relationship);
			if(type != null && type.endsWith("_part_of")){
				final String child = FLEFRecordHelper.getChildValue(relationship, PlaceRelationshipReader.TAG_SUBJECT_PLACE);
				if(child != null)
					placeParents.computeIfAbsent(child, key -> new ArrayList<>()).add(relationship);
			}
		}

		progress.onProgress(-1, I18N.t("progress.export.header"));
		writeHeader();

		int done = 0;
		final int total = Math.max(1, individualH.size() + familyH.size() + sourceH.size());
		for(final FLEFRecord individual : model.getRecordsByType(IndividualReader.TYPE)){
			writeIndividual(individual);
			progress.onProgress((int)(90L * (++ done) / total), I18N.t("progress.export.individuals"));
		}
		for(final Map.Entry<ExportView.Family, String> entry : familyH.entrySet()){
			writeFamily(entry.getKey(), entry.getValue());
			progress.onProgress((int)(90L * (++ done) / total), I18N.t("progress.export.families"));
		}
		if(withSources){
			for(final FLEFRecord source : model.getRecordsByType(SourceReader.TYPE)){
				if(sourceH.containsKey(source.getId()))
					writeSource(source);
				progress.onProgress((int)(90L * (++ done) / total), I18N.t("progress.export.sources"));
			}
			for(final FLEFRecord repository : model.getRecordsByType(RepositoryReader.TYPE))
				writeRepository(repository);
		}
		if(options.includeMedia())
			for(final FLEFRecord media : model.getRecordsByType(MediaReader.TYPE))
				writeMedia(media);
		//the events nobody takes part in are events all the same
		for(final FLEFRecord event : model.getRecordsByType(EventReader.TYPE))
			if(!eventH.containsKey(event.getId()))
				eventHandle(new ExportView.EventUse(event, List.of(), List.of()));
		//the places nobody uses are places all the same
		for(final FLEFRecord place : model.getRecordsByType(PlaceReader.TYPE))
			placeHandle(place.getId());

		finish();
		return report;
	}

	/**
	 * @return	Whether the source is one that only holds media (the importer makes one for each media that a record has): it is written
	 * 	as the references to the media, not as a source.
	 */
	private boolean isMediaOnly(final FLEFRecord source){
		if(!options.includeMedia() || FLEFRecordHelper.findChildren(source, SourceReader.TAG_MEDIA).isEmpty())
			return false;

		for(final FLEFRecord child : source.getChildren())
			switch(child.getTag()){
				case SourceReader.TAG_TITLE, SourceReader.TAG_MEDIA, "audit" -> {}
				default -> {
					return false;
				}
			}
		return true;
	}

	/** @return	The ids of the sources that a citation cites in another way than as the media that the source holds. */
	private Set<String> sourcesCitedOtherwise(){
		final Set<String> result = new HashSet<>();
		for(final FLEFRecord record : model.getRecords())
			collectCitedOtherwise(record, result);
		return result;
	}

	private void collectCitedOtherwise(final FLEFRecord record, final Set<String> result){
		for(final FLEFRecord child : record.getChildren()){
			if(SourceCitationReader.TAG_SOURCE.equals(child.getTag()) && FLEFRecordHelper.findChild(child, SourceCitationReader.TAG_SOURCE) != null){
				if(mediaCitation(child) == null)
					result.add(SourceCitationReader.extractSource(child));
			}
			else
				collectCitedOtherwise(child, result);
		}
	}

	/**
	 * @return	Whether the family is only a couple that the participation in the same event makes (no group, no relationship, no
	 * 	children): Gramps keeps such an event with its participants, and has no family for it.
	 */
	private static boolean isBare(final ExportView.Family family){
		return (family.group() == null && family.union() == null && family.children().isEmpty());
	}

	private void assignHandles(){
		int index = 0;
		for(final FLEFRecord individual : model.getRecordsByType(IndividualReader.TYPE))
			individualH.put(individual.getId(), "_i" + (++ index));
		index = 0;
		for(final ExportView.Family family : view.families())
			if(!isBare(family))
				familyH.put(family, "_f" + (++ index));
		if(withSources){
			index = 0;
			final Set<String> citedOtherwise = (options.includeMedia()? sourcesCitedOtherwise(): Set.of());
			for(final FLEFRecord source : model.getRecordsByType(SourceReader.TYPE))
				if(!isMediaOnly(source) || citedOtherwise.contains(source.getId()))
					sourceH.put(source.getId(), "_s" + (++ index));
			index = 0;
			for(final FLEFRecord repository : model.getRecordsByType(RepositoryReader.TYPE))
				repositoryH.put(repository.getId(), "_r" + (++ index));
		}
		if(options.includeMedia()){
			index = 0;
			for(final FLEFRecord media : model.getRecordsByType(MediaReader.TYPE))
				mediaH.put(media.getId(), "_o" + (++ index));
		}
	}

	private void finish(){
		report.exported(ExportCategory.INDIVIDUALS, individualH.size());
		report.total(ExportCategory.FAMILIES, familyH.size());
		report.exported(ExportCategory.FAMILIES, familyH.size());
		int groups = 0;
		for(final ExportView.Family family : familyH.keySet())
			if(family.group() != null)
				groups ++;
		report.exported(ExportCategory.GROUPS, groups);
		report.exported(ExportCategory.PLACES, placeCount);
		report.exported(ExportCategory.EVENTS, view.ownedEvents());
		if(withSources){
			report.exported(ExportCategory.SOURCES, sourceH.size());
			report.exported(ExportCategory.REPOSITORIES, repositoryH.size());
		}
		else{
			report.exclude(ExportCategory.SOURCES);
			report.exclude(ExportCategory.REPOSITORIES);
		}
		if(options.includeMedia())
			report.exported(ExportCategory.MEDIA, mediaH.size());
		else
			report.exclude(ExportCategory.MEDIA);

		int others = 0;
		for(final FLEFRecord relationship : model.getRecordsByType(RelationshipReader.TYPE)){
			final String type = RelationshipReader.extractType(relationship);
			if(!RelationshipReader.isTypeChild(type) && !RelationshipReader.isTypePartner(type) && !RelationshipReader.isTypeGroupMember(type))
				others ++;
		}
		lost.merge("relationships", others - associatesWritten, Integer::sum);
		int otherGroups = 0;
		for(final FLEFRecord group : model.getRecordsByType(GroupReader.TYPE))
			if(!GroupReader.ENUM_TYPE_FAMILY.equalsIgnoreCase(GroupReader.extractType(group)))
				otherGroups ++;
		lost.merge("groups", otherGroups, Integer::sum);
		lost.merge("steps", view.stepChildren(), Integer::sum);
		lost.merge("identities", model.getRecordsByType("IDENTITY_HYPOTHESIS").size(), Integer::sum);

		final String[][] messages = {
			{"contradicting", "export.warning.contradicting"}, {"names", "export.warning.name_details"}, {"media_details", "export.warning.media_details"},
			{"phrases", "export.warning.date_phrases"}, {"steps", "export.warning.step_children"},
			{"relationships", "export.warning.relationships"}, {"groups", "export.warning.groups"},
			{"identities", "export.warning.identity_hypotheses"}};
		for(final String[] message : messages){
			final int count = lost.getOrDefault(message[0], 0);
			if(count > 0)
				report.warn(I18N.tf(message[1], count));
		}
	}

	/* ======================================================================
	 *                          XML helpers
	 * ====================================================================== */

	/** @return	The text of an attribute value: the line breaks and tabs are written as character references (or the parser turns them into spaces). */
	static String esc(final String text){
		return StringUtils.replaceEach(escText(text), new String[]{"\n", "\t"}, new String[]{"&#10;", "&#9;"});
	}

	/**
	 * @return	The text of an element: the characters that XML cannot hold are dropped (control characters, lone surrogates; a valid
	 * 	surrogate pair is a code point and stays), the carriage returns are written as a character reference (or the parser turns them into
	 * 	line feeds).
	 */
	static String escText(final String text){
		final String clean = INVALID_XML.matcher(StringUtils.defaultString(text)).replaceAll("");
		return StringUtils.replaceEach(clean, new String[]{"&", "<", ">", "\"", "\r"}, new String[]{"&amp;", "&lt;", "&gt;", "&quot;", "&#13;"});
	}

	private static String attr(final String name, final String value){
		return (value != null? " " + name + "=\"" + esc(value) + "\"": "");
	}

	private static String element(final String name, final String text){
		return (StringUtils.isNotEmpty(text)? "<" + name + ">" + escText(text) + "</" + name + ">": "");
	}

	private static String ref(final String name, final String handle){
		return "<" + name + " hlink=\"" + handle + "\"/>";
	}

	private static String id(final String handle){
		return handle.charAt(1) + StringUtils.leftPad(handle.substring(2), 4, '0');
	}

	private static String label(final String type){
		final String text = Strings.CS.replace(StringUtils.defaultString(type), "_", " ");
		return StringUtils.capitalize(text);
	}

	private static String priv(final FLEFRecord record){
		final String privacy = StringUtils.defaultString(FLEFRecordHelper.getChildValue(record, PrivacyReader.TAG_PRIVACY + "." + PrivacyReader.TAG_LEVEL));
		return (PrivacyReader.isConfidential(privacy) || PrivacyReader.isRestricted(privacy)? " priv=\"1\"": "");
	}

	private static String change(final FLEFRecord record){
		String when = FLEFRecordHelper.getChildValue(record, "audit.creation.date");
		for(final FLEFRecord update : FLEFRecordHelper.findChildren(record, "audit.update")){
			final String date = FLEFRecordHelper.getChildValue(update, "date");
			if(date != null)
				when = date;
		}
		long epoch = 0;
		if(StringUtils.isNotBlank(when))
			try{
				epoch = OffsetDateTime.parse(when.trim()).toEpochSecond();
			}
			catch(final DateTimeParseException ignored){
				//no usable date: the epoch
			}
		return " change=\"" + epoch + "\"";
	}

	/* ======================================================================
	 *                          Header, dates
	 * ====================================================================== */

	private void writeHeader(){
		header.append("<header>\n<created date=\"").append(LocalDate.now(ZoneOffset.UTC)).append("\" version=\"5.2.0\"/>\n");
		String name = null;
		final StringBuilder researcher = new StringBuilder();
		String address = null;
		String phone = null;
		String email = null;
		for(final FLEFRecord submitter : FLEFRecordHelper.findChildren(model.getHeader(), "submitter")){
			if(name == null)
				name = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(submitter, ContactReader.TAG_REMARK));
			for(final FLEFRecord contact : FLEFRecordHelper.findChildren(submitter, "contact")){
				final String contactName = FLEFRecordHelper.getChildValue(contact, ContactReader.TAG_NAME_VALUE);
				if(name == null && StringUtils.isNotBlank(contactName))
					name = contactName;
				final String value = StringUtils.trimToNull(ContactReader.extractValue(contact));
				if(value == null)
					continue;

				switch(StringUtils.defaultString(ContactReader.extractType(contact)).toLowerCase(Locale.ROOT)){
					case ContactReader.ENUM_TYPE_POSTAL -> address = (address != null? address: value);
					case ContactReader.ENUM_TYPE_PHONE, ContactReader.ENUM_TYPE_MOBILE -> phone = (phone != null? phone: value);
					case ContactReader.ENUM_TYPE_EMAIL -> email = (email != null? email: value);
					default -> {}
				}
			}
		}
		researcher.append(element("resname", name)).append(element("resaddr", address)).append(element("resphone", phone))
			.append(element("resemail", email));
		if(!researcher.isEmpty())
			header.append("<researcher>").append(researcher).append("</researcher>\n");
		header.append("</header>\n");
	}

	/** @return	The date element of Gramps for the date, an empty string if there is none. */
	private String date(final ExportDate.Value value){
		if(value == null)
			return "";

		final ExportDate.Single first = value.first();
		final ExportDate.Single second = value.second();
		if(first == null && second == null){
			if(StringUtils.isBlank(value.originalText()))
				return "";
			lost.merge("phrases", 1, Integer::sum);
			return "<datestr" + attr("val", value.originalText()) + "/>";
		}

		final ExportDate.Single reference = (first != null? first: second);
		//a calendar that Gramps has no format for is not written as a Gregorian date: the text is kept
		if(!isKnownCalendar(first) || !isKnownCalendar(second)){
			lost.merge("phrases", 1, Integer::sum);
			return "<datestr" + attr("val", (value.originalText() != null? value.originalText()
				: describe(value) + " (" + reference.calendar() + ")")) + "/>";
		}
		final String common = quality(reference) + calendar(reference) + (reference.dual()? " dualdated=\"1\"": "");
		if(first != null && second != null)
			return "<" + (value.kind() == ExportDate.Kind.SPANNING? "datespan": "daterange") + attr("start", val(first)) + attr("stop", val(second))
				+ common + "/>";

		final String type = switch(value.kind()){
			case POINT -> ("stated".equals(reference.basis())? "about": null);
			case BOUNDED -> (first != null? "after": "before");
			case SPANNING -> (first != null? "from": "to");
		};
		return "<dateval" + attr("val", val(reference)) + attr("type", type) + common + "/>";
	}

	/** @return	Whether Gramps can say a date of the calendar (a missing date is fine). */
	private static boolean isKnownCalendar(final ExportDate.Single single){
		if(single == null)
			return true;

		final String calendar = single.calendar();
		return (ExportDate.CALENDAR_GREGORIAN.equals(calendar) || CALENDARS.containsKey(calendar) || NEW_YEAR_RULES.containsKey(calendar));
	}

	private static String quality(final ExportDate.Single single){
		return switch(StringUtils.defaultString(single.basis())){
			case "", "stated" -> "";
			case "calculated" -> " quality=\"calculated\"";
			default -> " quality=\"estimated\"";
		};
	}

	private static String calendar(final ExportDate.Single single){
		//a year-start style is the Julian or the Gregorian calendar with a new-year rule (the days before 15 October 1582 are Julian)
		final String rule = NEW_YEAR_RULES.get(single.calendar());
		if(rule != null){
			final int key = yearOf(single) * 10000 + Math.max(0, single.month()) * 100 + (single.month() > 0? Math.max(0, single.day()): 0);
			return (key < GREGORIAN_START? " cformat=\"Julian\"": "") + " newyear=\"" + rule + "\"";
		}

		final String name = CALENDARS.get(single.calendar());
		return (name != null? " cformat=\"" + name + "\"": "");
	}

	/** The year as Gramps writes it: the Venetan year is the one written by Gramps minus one. */
	private static int yearOf(final ExportDate.Single single){
		return single.year() + (DateReader.ENUM_CALENDAR_VENETAN.equals(single.calendar())? 1: 0);
	}

	private static String val(final ExportDate.Single single){
		final int month = Math.max(0, single.month());
		final int day = (month > 0? Math.max(0, single.day()): 0);
		return (single.bce()? "-": "") + String.format(Locale.ROOT, "%04d-%02d-%02d", yearOf(single), month, day);
	}

	/** The date of a fact that held between two dates: the same date at both ends is a single date. */
	private static ExportDate.Value validity(final ExportDate.Value from, final ExportDate.Value to){
		if(from == null && to == null)
			return null;

		//a date between two dates, as the importer reads it: the fact started no later than the last one and ended no earlier than the first
		if(from != null && to != null && from.kind() == ExportDate.Kind.BOUNDED && to.kind() == ExportDate.Kind.BOUNDED
				&& from.first() == null && from.second() != null && to.second() == null && to.first() != null){
			final ExportDate.Single low = to.first();
			final ExportDate.Single high = from.second();
			return (low.equals(high)
				? new ExportDate.Value(ExportDate.Kind.POINT, low, null, null)
				: new ExportDate.Value(ExportDate.Kind.BOUNDED, low, high, null));
		}
		//"after" and "before" a date, that the importer reads as the end and as the start of the validity
		if(from == null && to != null && to.kind() == ExportDate.Kind.BOUNDED && to.first() != null && to.second() == null)
			return new ExportDate.Value(ExportDate.Kind.BOUNDED, to.first(), null, null);
		if(to == null && from != null && from.kind() == ExportDate.Kind.BOUNDED && from.first() == null && from.second() != null)
			return new ExportDate.Value(ExportDate.Kind.BOUNDED, null, from.second(), null);
		final ExportDate.Single start = (from != null? (from.first() != null? from.first(): from.second()): null);
		final ExportDate.Single end = (to != null? (to.second() != null? to.second(): to.first()): null);
		if(start != null && start.equals(end))
			return new ExportDate.Value(ExportDate.Kind.POINT, start, null, null);
		return new ExportDate.Value(ExportDate.Kind.SPANNING, start, end, null);
	}

	/* ======================================================================
	 *                          Notes, citations, media links
	 * ====================================================================== */

	private String newNote(final String text){
		return newNote(text, "General", false, "");
	}

	private String newNote(final String text, final String type, final boolean restricted, final String styles){
		final String handle = "_n" + (++ noteCount);
		notes.append("<note handle=\"").append(handle).append("\" id=\"").append(id(handle)).append("\" type=\"").append(esc(type)).append('"')
			.append(restricted? " priv=\"1\"": "").append(" change=\"0\">").append(element("text", text)).append(styles).append("</note>\n");
		return ref("noteref", handle);
	}

	/** The notes of a record: the title of a note is its type (what the importer makes the title of), its Markdown becomes styles. */
	private String noteRefs(final FLEFRecord record){
		final StringBuilder sb = new StringBuilder();
		for(final FLEFRecord note : FLEFRecordHelper.findChildren(record, NoteReader.TAG_NOTE)){
			final String text = StringUtils.trimToNull(RECORD_LINK.matcher(StringUtils.defaultString(NoteReader.extractText(note))).replaceAll("$1"));
			if(text == null)
				continue;

			final String title = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(note, NoteReader.TAG_TITLE));
			final String type = (title != null? title: (NoteReader.isResearch(note)? "Research": "General"));
			String plain = text;
			String styles = "";
			if(NoteReader.MIME_MARKDOWN.equals(NoteReader.normalizeMime(FLEFRecordHelper.getChildValue(note, NoteReader.TAG_MIME)))){
				final StringBuilder out = new StringBuilder();
				final List<Style> list = new ArrayList<>();
				parseMarkdown(text, out, list);
				plain = out.toString();
				styles = styleElements(list);
			}
			sb.append(newNote(plain, type, !priv(note).isEmpty(), styles));
		}
		return sb.toString();
	}

	/** A style of a note: bold, italic or a link, from a position to another one (in characters of the plain text). */
	private record Style(String name, String value, int start, int end){}

	/** Takes the marks of Markdown away from the text, and tells where they were. */
	private static void parseMarkdown(final String text, final StringBuilder out, final List<Style> styles){
		final Matcher matcher = MARKUP.matcher(text);
		int position = 0;
		while(matcher.find()){
			out.append(text, position, matcher.start());
			final int start = out.codePointCount(0, out.length());
			final String name;
			final String inner;
			String value = null;
			if(matcher.group(1) != null){
				name = "bold";
				inner = matcher.group(1);
			}
			else if(matcher.group(2) != null){
				name = "italic";
				inner = matcher.group(2);
			}
			else{
				name = "link";
				inner = matcher.group(3);
				value = Strings.CS.replace(Strings.CS.replace(matcher.group(4), "%20", " "), "%29", ")");
			}
			parseMarkdown(inner, out, styles);
			styles.add(new Style(name, value, start, out.codePointCount(0, out.length())));
			position = matcher.end();
		}
		out.append(text, position, text.length());
	}

	private static String styleElements(final List<Style> styles){
		final StringBuilder sb = new StringBuilder();
		for(final Style style : styles)
			sb.append("<style").append(attr("name", style.name())).append(attr("value", style.value())).append("><range start=\"")
				.append(style.start()).append("\" end=\"").append(style.end()).append("\"/></style>");
		return sb.toString();
	}

	/** A media that a record uses, with the part of it that is used and what is said of that. */
	private record MediaUse(String mediaId, FLEFRecord crop, List<String> remarks){}

	/**
	 * The media of a record: the preferred image first (the importer takes the first as the preferred one), the linked media, and the
	 * ones that the citations of a source made of media cite.
	 */
	private String mediaRefs(final FLEFRecord record){
		if(!options.includeMedia())
			return "";

		final List<MediaUse> uses = new ArrayList<>();
		final FLEFRecord preferred = FLEFRecordHelper.findChild(record, IndividualReader.TAG_PREFERRED_IMAGE);
		if(preferred != null)
			uses.add(new MediaUse(FLEFRecordHelper.getChildValue(preferred, "media"), FLEFRecordHelper.findChild(preferred, "crop"), List.of()));
		for(final FLEFRecord link : FLEFRecordHelper.findChildren(record, "media")){
			uses.add(new MediaUse(FLEFRecordHelper.getChildValue(link, "media"), FLEFRecordHelper.findChild(link, "crop"), List.of()));
			if(StringUtils.isNotBlank(FLEFRecordHelper.getChildValue(link, "caption")))
				lost.merge("media_details", 1, Integer::sum);
		}
		for(final FLEFRecord citation : citationsOf(record)){
			final List<MediaUse> cited = mediaCitation(citation);
			if(cited != null)
				uses.addAll(cited);
		}
		return objrefs(uses);
	}

	private String objrefs(final List<MediaUse> uses){
		if(!options.includeMedia())
			return "";

		final StringBuilder sb = new StringBuilder();
		final Set<String> written = new HashSet<>();
		for(final MediaUse use : uses){
			final String handle = (use.mediaId() != null? mediaH.get(use.mediaId()): null);
			if(handle == null)
				continue;

			final String region = region(use.mediaId(), use.crop());
			if(!written.add(handle + "|" + region + "|" + String.join("\n", use.remarks())))
				continue;

			sb.append("<objref hlink=\"").append(handle).append("\">").append(region);
			for(final String remark : use.remarks())
				sb.append(newNote(remark));
			sb.append("</objref>");
		}
		return sb.toString();
	}

	/** The region of an image that a crop selects, in percent (FLEF keeps pixels): it needs the size of the image, read from its file. */
	private String region(final String mediaId, final FLEFRecord crop){
		if(crop == null)
			return "";

		final int[] size = imageSize(mediaId);
		try{
			final double x = Double.parseDouble(FLEFRecordHelper.getChildValue(crop, "x"));
			final double y = Double.parseDouble(FLEFRecordHelper.getChildValue(crop, "y"));
			final double width = Double.parseDouble(FLEFRecordHelper.getChildValue(crop, "width"));
			final double height = Double.parseDouble(FLEFRecordHelper.getChildValue(crop, "height"));
			//(Gramps wants whole percentages)
			if(size != null)
				return String.format(Locale.ROOT, "<region corner1_x=\"%d\" corner1_y=\"%d\" corner2_x=\"%d\" corner2_y=\"%d\"/>",
					percent(x, size[0]), percent(y, size[1]), percent(x + width, size[0]), percent(y + height, size[1]));
		}
		catch(final NumberFormatException | NullPointerException ignored){
			//not a crop
		}
		lost.merge("media_details", 1, Integer::sum);
		return "";
	}

	/** @return	The part of the whole, as a whole percentage between 0 and 100. */
	private static long percent(final double part, final double whole){
		return Math.clamp(Math.round(100. * part / whole), 0L, 100L);
	}

	/** @return	The width and the height of the image of the media, {@code null} if its file cannot be read. */
	private int[] imageSize(final String mediaId){
		final int[] size = imageSizes.computeIfAbsent(mediaId, k -> readImageSize(model.getRecordById(mediaId)));
		return (size.length == 2? size: null);
	}

	/** @return	The file of a media: a relative name is resolved against the directory of the project, if the options have it. */
	static Path resolveFile(final String uri, final Path projectDirectory){
		final Path file = Path.of(uri);
		return (projectDirectory != null && !file.isAbsolute()? projectDirectory.resolve(file): file);
	}

	private int[] readImageSize(final FLEFRecord media){
		final String uri = (media != null? MediaReader.extractUri(media): null);
		if(uri == null)
			return NO_SIZE;

		try{
			final Path file = resolveFile(uri, options.projectDirectory());
			if(!Files.isRegularFile(file))
				return NO_SIZE;

			try(final ImageInputStream in = ImageIO.createImageInputStream(file.toFile())){
				final Iterator<ImageReader> readers = (in != null? ImageIO.getImageReaders(in): null);
				if(readers == null || !readers.hasNext())
					return NO_SIZE;

				final ImageReader reader = readers.next();
				try{
					reader.setInput(in);
					return new int[]{reader.getWidth(0), reader.getHeight(0)};
				}
				finally{
					reader.dispose();
				}
			}
		}
		catch(final IOException | RuntimeException ignored){
			return NO_SIZE;
		}
	}

	/**
	 * @return	The media that the citation cites when the citation is of a source made of media (the importer makes one of those for each
	 * 	media a record has): they are written as references to the media; {@code null} if the citation is not one of those.
	 */
	private List<MediaUse> mediaCitation(final FLEFRecord citation){
		if(!options.includeMedia() || SourceCitationReader.isContradicting(citation)
				|| StringUtils.isNotBlank(FLEFRecordHelper.getChildValue(citation, SourceCitationReader.TAG_LOCATOR)))
			return null;

		final String sourceId = SourceCitationReader.extractSource(citation);
		final FLEFRecord source = (sourceId != null? model.getRecordById(sourceId): null);
		if(source == null || FLEFRecordHelper.findChildren(source, SourceReader.TAG_MEDIA).isEmpty())
			return null;

		final List<MediaUse> uses = new ArrayList<>();
		for(final FLEFRecord extract : ExtractReader.extractsOf(citation, model)){
			final FLEFRecord part = FLEFRecordHelper.findChild(extract, ExtractReader.TAG_MEDIA_PART);
			final String mediaId = (part != null? FLEFRecordHelper.getChildValue(part, ExtractReader.TAG_MEDIA): null);
			if(mediaId == null || ExtractReader.extractText(extract) != null)
				return null;

			uses.add(new MediaUse(mediaId, FLEFRecordHelper.findChild(part, ExtractReader.TAG_CROP), ExtractReader.extractRemarks(extract)));
		}
		return (uses.isEmpty()? null: uses);
	}

	private List<FLEFRecord> citationsOf(final FLEFRecord record){
		if(!withSources)
			return List.of();

		final List<FLEFRecord> result = new ArrayList<>();
		result.addAll(FLEFRecordHelper.findChildren(record, "source"));
		result.addAll(FLEFRecordHelper.findChildren(record, "date.source"));
		result.addAll(FLEFRecordHelper.findChildren(record, "place.source"));
		result.addAll(FLEFRecordHelper.findChildren(record, "cause.source"));
		result.addAll(FLEFRecordHelper.findChildren(record, "valid_from.source"));
		//Gramps notes cannot cite: what a note cites is cited by the record
		result.addAll(FLEFRecordHelper.findChildren(record, "note.source"));
		return result;
	}

	/**
	 * Gramps has five levels of confidence, from very low (0) to very high (4): primary information is high, secondary is normal, the
	 * rest is low; {@code null} when the citation says nothing of that.
	 */
	private static String confidence(final FLEFRecord citation){
		if(FLEFRecordHelper.findChild(citation, "evidence") == null)
			return null;

		final String information = FLEFRecordHelper.getChildValue(citation, "evidence.information_type");
		if(EvidenceQualifiersReader.INFORMATION_TYPE_PRIMARY.equals(information))
			return CONFIDENCE_PRIMARY;
		return (EvidenceQualifiersReader.INFORMATION_TYPE_SECONDARY.equals(information)? CONFIDENCE_SECONDARY: CONFIDENCE_OTHER);
	}

	private String citationRefs(final List<FLEFRecord> list){
		final StringBuilder sb = new StringBuilder();
		final Set<String> used = new HashSet<>();
		for(final FLEFRecord citation : list){
			final String source = SourceCitationReader.extractSource(citation);
			final String sourceHandle = (source != null? sourceH.get(source): null);
			if(sourceHandle == null)
				continue;

			if(SourceCitationReader.isContradicting(citation)){
				lost.merge("contradicting", 1, Integer::sum);
				continue;
			}
			//a citation of a source made of media is a reference to the media
			if(mediaCitation(citation) != null)
				continue;

			final String locator = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(citation, SourceCitationReader.TAG_LOCATOR));
			final List<String> remarks = new ArrayList<>();
			final List<MediaUse> media = new ArrayList<>();
			if(options.sources() == SourceLevel.FULL)
				for(final FLEFRecord extract : ExtractReader.extractsOf(citation, model)){
					final String text = StringUtils.trimToNull(ExtractReader.extractText(extract));
					if(text != null)
						remarks.add(text);
					remarks.addAll(ExtractReader.extractRemarks(extract));
					final FLEFRecord part = FLEFRecordHelper.findChild(extract, ExtractReader.TAG_MEDIA_PART);
					final String mediaId = (part != null? FLEFRecordHelper.getChildValue(part, ExtractReader.TAG_MEDIA): null);
					if(mediaId != null)
						media.add(new MediaUse(mediaId, FLEFRecordHelper.findChild(part, ExtractReader.TAG_CROP), List.of()));
				}
			final String confidence = confidence(citation);
			final String privacy = priv(citation);
			final String objrefs = objrefs(media);
			final String key = sourceHandle + "|" + locator + "|" + confidence + "|" + String.join("\n", remarks) + "|" + objrefs + "|" + privacy;
			String handle = citationH.get(key);
			if(handle == null){
				handle = "_c" + (++ citationCount);
				citationH.put(key, handle);
				citations.append("<citation handle=\"").append(handle).append("\" id=\"").append(id(handle)).append('"').append(privacy)
					.append(change(citation)).append('>').append(element("page", locator));
				if(confidence != null)
					citations.append("<confidence>").append(confidence).append("</confidence>");
				for(final String remark : remarks)
					citations.append(newNote(remark));
				citations.append(objrefs).append(ref("sourceref", sourceHandle)).append("</citation>\n");
			}
			if(used.add(handle))
				sb.append(ref("citationref", handle));
		}
		return sb.toString();
	}

	/* ======================================================================
	 *                          Places
	 * ====================================================================== */

	/** @return	The handle of the place the citation points to (a place made of the text if the place is not a record), {@code null} if none. */
	private String placeOf(final FLEFRecord citation){
		if(citation == null)
			return null;

		final String placeId = FLEFRecordHelper.getChildValue(citation, "place");
		if(placeId != null && model.getRecordById(placeId) != null)
			return placeHandle(placeId);

		final String text = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(citation, "original_text"));
		if(text == null)
			return null;

		final String key = "text:" + text;
		String handle = placeH.get(key);
		if(handle == null){
			handle = "_p" + (++ placeCount);
			placeH.put(key, handle);
			places.append("<placeobj handle=\"").append(handle).append("\" id=\"").append(id(handle)).append("\" type=\"Unknown\" change=\"0\">")
				.append(element("ptitle", text)).append("<pname value=\"").append(esc(text)).append("\"/></placeobj>\n");
		}
		return handle;
	}

	private String placeHandle(final String placeId){
		String handle = placeH.get(placeId);
		if(handle != null)
			return handle;

		final FLEFRecord place = model.getRecordById(placeId);
		handle = "_p" + (++ placeCount);
		placeH.put(placeId, handle);
		//a place can be part of many places, each one for a time
		final StringBuilder containers = new StringBuilder();
		for(final FLEFRecord relationship : placeParents.getOrDefault(placeId, List.of())){
			final String parentId = FLEFRecordHelper.getChildValue(relationship, PlaceRelationshipReader.TAG_TARGET_PLACE);
			if(parentId == null || model.getRecordById(parentId) == null)
				continue;

			containers.append("<placeref hlink=\"").append(placeHandle(parentId)).append("\">")
				.append(date(validity(ExportDate.read(FLEFRecordHelper.findChild(relationship, PlaceRelationshipReader.TAG_VALID_FROM)),
					ExportDate.read(FLEFRecordHelper.findChild(relationship, PlaceRelationshipReader.TAG_VALID_TO))))).append("</placeref>");
		}

		final StringBuilder sb = new StringBuilder();
		final String placeType = StringUtils.defaultString(PlaceReader.extractType(place)).toLowerCase(Locale.ROOT);
		final String type = PLACE_TYPES.getOrDefault(placeType, (placeType.isEmpty()? "Unknown": label(placeType)));
		sb.append("<placeobj handle=\"").append(handle).append("\" id=\"").append(id(handle)).append("\" type=\"").append(esc(type)).append('"')
			.append(change(place)).append(priv(place)).append('>');
		final List<String> names = PlaceReader.extractNames(place);
		final String name = (names.isEmpty()? placeId: names.getFirst());
		sb.append(element("ptitle", name));
		final List<FLEFRecord> nameStructures = FLEFRecordHelper.findChildren(place, PlaceReader.TAG_NAME);
		if(nameStructures.isEmpty())
			sb.append("<pname value=\"").append(esc(name)).append("\"/>");
		for(final FLEFRecord structure : nameStructures){
			final String value = FLEFRecordHelper.getChildValue(structure, PlaceReader.TAG_NAME_VALUE);
			if(value == null)
				continue;

			sb.append("<pname value=\"").append(esc(value)).append('"').append(attr("lang", FLEFRecordHelper.getChildValue(structure, "locale")))
				.append('>').append(date(validity(ExportDate.read(FLEFRecordHelper.findChild(structure, "valid_from")),
					ExportDate.read(FLEFRecordHelper.findChild(structure, "valid_to"))))).append("</pname>");
		}
		final GeoCoordinate coordinates = GeoCoordinate.parse(PlaceReader.extractCoordinates(place));
		if(coordinates != null)
			sb.append("<coord long=\"").append(String.format(Locale.ROOT, "%.6f", coordinates.longitude())).append("\" lat=\"")
				.append(String.format(Locale.ROOT, "%.6f", coordinates.latitude())).append("\"/>");
		sb.append(containers);
		sb.append(mediaRefs(place)).append(noteRefs(place)).append(citationRefs(citationsOf(place)));
		sb.append("</placeobj>\n");
		places.append(sb);
		return handle;
	}

	/* ======================================================================
	 *                          Events
	 * ====================================================================== */

	private String eventType(final String type){
		final String mapped = EVENT_TYPES.get(type);
		if(mapped != null)
			return mapped;
		return (type.isEmpty() || "event".equals(type) || "fact".equals(type)? "Custom": label(type));
	}

	/** @return	The handle of the event, written the first time it is asked for. */
	private String eventHandle(final ExportView.EventUse use){
		final String known = eventH.get(use.event().getId());
		if(known != null)
			return known;

		final FLEFRecord event = use.event();
		final String cause = StringUtils.trimToNull(EventReader.extractCauseReason(event));
		final String handle = newEvent(eventType(use.type()), ExportDate.read(FLEFRecordHelper.findChild(event, EventReader.TAG_DATE)),
			FLEFRecordHelper.findChild(event, EventReader.TAG_PLACE), StringUtils.trimToNull(EventReader.extractDescription(event)), cause,
			event);
		eventH.put(event.getId(), handle);
		return handle;
	}

	private String newEvent(final String type, final ExportDate.Value date, final FLEFRecord place, final String description,
			final String cause, final FLEFRecord holder){
		final String handle = "_e" + (++ eventCount);
		final StringBuilder sb = new StringBuilder();
		sb.append("<event handle=\"").append(handle).append("\" id=\"").append(id(handle)).append('"').append(priv(holder)).append(change(holder))
			.append('>').append(element("type", type)).append(date(date));
		final String placeHandle = placeOf(place);
		if(placeHandle != null)
			sb.append(ref("place", placeHandle));
		sb.append(element("description", description));
		if(cause != null)
			sb.append("<attribute type=\"Cause\" value=\"").append(esc(cause)).append("\"/>");
		sb.append(noteRefs(holder)).append(citationRefs(citationsOf(holder))).append(mediaRefs(holder));
		sb.append("</event>\n");
		events.append(sb);
		return handle;
	}

	private String eventRefs(final String individualId){
		final StringBuilder sb = new StringBuilder();
		for(final ExportView.EventUse use : view.eventsOf(individualId))
			sb.append(eventRef(eventHandle(use), participationOf(use.principals(), individualId)));
		for(final ExportView.Participation other : view.participationsAsOther(individualId))
			sb.append(eventRef(eventHandle(other.use()), other.participation()));
		//the participation of a spouse in the event of the family has its own evidence, that the family cannot hold
		for(final ExportView.Family family : view.familiesAsPartner(individualId))
			for(final ExportView.EventUse use : family.events()){
				final FLEFRecord participation = participationOf(use.principals(), individualId);
				if(isBare(family)){
					sb.append(eventRef(eventHandle(use), participation));
					continue;
				}
				if(participation != null && (!FLEFRecordHelper.findChildren(participation, "source").isEmpty()
						|| !FLEFRecordHelper.findChildren(participation, NoteReader.TAG_NOTE).isEmpty()))
					sb.append(eventRef(eventHandle(use), participation));
			}
		return sb.toString();
	}

	private static FLEFRecord participationOf(final List<FLEFRecord> participations, final String individualId){
		for(final FLEFRecord participation : participations)
			if(individualId.equals(participant(participation)))
				return participation;
		return null;
	}

	/** The reference to an event, with the role of the participant and what is said of the participation. */
	private String eventRef(final String handle, final FLEFRecord participation){
		final String role = StringUtils.trimToEmpty(participation != null
			? FLEFRecordHelper.getChildValue(participation, EventParticipationReader.TAG_ROLE): null).toLowerCase(Locale.ROOT);
		final String label = switch(role){
			case "", EventParticipationReader.ENUM_ROLE_PRINCIPAL -> "Primary";
			case EventParticipationReader.ENUM_ROLE_OFFICIANT -> "Clergy";
			case EventParticipationReader.ENUM_ROLE_SPONSOR -> "Godparent";
			default -> label(role);
		};
		return "<eventref hlink=\"" + handle + "\" role=\"" + esc(label) + "\"" + (participation != null? priv(participation): "") + ">"
			+ (participation != null? noteRefs(participation) + citationRefs(citationsOf(participation)): "") + "</eventref>";
	}

	private static String participant(final FLEFRecord participation){
		return FLEFRecordHelper.getChildValue(participation, EventParticipationReader.TAG_PARTICIPANT + "."
			+ EventParticipationReader.TAG_PARTICIPANT_INDIVIDUAL);
	}

	/* ======================================================================
	 *                          Individuals
	 * ====================================================================== */

	private void writeIndividual(final FLEFRecord individual){
		final String id = individual.getId();
		final String handle = individualH.get(id);
		final StringBuilder sb = new StringBuilder();
		sb.append("<person handle=\"").append(handle).append("\" id=\"").append(id(handle)).append('"').append(priv(individual))
			.append(change(individual)).append('>');
		final SexType sex = PreferredSex.of(individual, model);
		sb.append("<gender>").append(sex == SexType.MALE? GENDER_MALE: (sex == SexType.FEMALE? GENDER_FEMALE: GENDER_UNKNOWN)).append("</gender>");

		boolean alternate = false;
		for(final FLEFRecord name : FLEFRecordHelper.findChildren(individual, IndividualReader.TAG_NAME)){
			final String text = name(name, alternate);
			if(text != null){
				sb.append(text);
				alternate = true;
			}
		}
		sb.append(eventRefs(id));
		final StringBuilder attributes = new StringBuilder();
		for(final FLEFRecord attribute : view.attributesOf(id))
			sb.append(attribute(attribute, attributes));
		sb.append(mediaRefs(individual));
		sb.append(attributes);
		for(final ExportView.Family family : view.familiesAsChild(id))
			if(familyH.containsKey(family))
				sb.append(ref("childof", familyH.get(family)));
		for(final ExportView.Family family : view.familiesAsPartner(id))
			if(familyH.containsKey(family))
				sb.append(ref("parentin", familyH.get(family)));
		sb.append(personRefs(id));
		sb.append(noteRefs(individual)).append(citationRefs(citationsOf(individual)));
		sb.append("</person>\n");
		people.append(sb);
	}

	/** The associations of the individual: the people that are associated to it, with the role they have (a godfather). */
	private String personRefs(final String individualId){
		if(associates == null){
			associates = new HashMap<>();
			for(final FLEFRecord relationship : model.getRecordsByType(RelationshipReader.TYPE))
				if(RelationshipReader.isTypeAssociate(RelationshipReader.extractType(relationship))){
					final String target = FLEFRecordHelper.getChildValue(relationship, RelationshipReader.TAG_TARGET_INDIVIDUAL);
					if(target != null)
						associates.computeIfAbsent(target, key -> new ArrayList<>()).add(relationship);
				}
		}

		final StringBuilder sb = new StringBuilder();
		for(final FLEFRecord relationship : associates.getOrDefault(individualId, List.of())){
			final String associate = individualH.get(FLEFRecordHelper.getChildValue(relationship, RelationshipReader.TAG_SUBJECT_INDIVIDUAL));
			if(associate == null)
				continue;

			associatesWritten ++;
			final String role = StringUtils.defaultIfBlank(RelationshipReader.extractRole(relationship), "Associate");
			sb.append("<personref hlink=\"").append(associate).append("\" rel=\"").append(esc(role)).append('"').append(priv(relationship)).append('>')
				.append(citationRefs(citationsOf(relationship))).append(noteRefs(relationship)).append("</personref>");
		}
		return sb.toString();
	}

	/** @return	The name element, {@code null} if the name has no part. */
	private String name(final FLEFRecord name, final boolean alternate){
		final List<String> given = new ArrayList<>();
		final StringBuilder surnames = new StringBuilder();
		final List<String> suffix = new ArrayList<>();
		final List<String> title = new ArrayList<>();
		final List<String> nickname = new ArrayList<>();
		final List<String> familyNickname = new ArrayList<>();
		String prefix = null;
		boolean hasSurname = false;
		for(final FLEFRecord part : FLEFRecordHelper.findChildren(name, "part")){
			final String type = StringUtils.defaultString(FLEFRecordHelper.getChildValue(part, "type")).toLowerCase(Locale.ROOT);
			final String value = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(part, "value"));
			if(value == null)
				continue;

			if(type.equals("title") || type.equals("prefix"))
				title.add(value);
			else if(type.equals("suffix") || type.equals("generation"))
				suffix.add(value);
			else if(type.equals("nickname"))
				nickname.add(value);
			else if(type.equals("family_nickname"))
				familyNickname.add(value);
			else if(type.equals("family_prefix"))
				prefix = (prefix != null? prefix + " " + value: value);
			else if(SURNAME_PARTS.contains(type)){
				//the prefix is the one that comes just before the surname
				surnames.append("<surname").append(attr("prefix", prefix)).append(attr("derivation", SURNAME_DERIVATIONS.get(type)))
					.append(hasSurname? " primary=\"0\"": " primary=\"1\"").append('>').append(esc(value)).append("</surname>");
				prefix = null;
				hasSurname = true;
			}
			else
				given.add(value);
			if(!FLEFRecordHelper.findChildren(part, "variant").isEmpty())
				lost.merge("names", 1, Integer::sum);
		}
		if(prefix != null){
			surnames.append("<surname").append(attr("prefix", prefix)).append(hasSurname? " primary=\"0\"": " primary=\"1\"").append("/>");
			hasSurname = true;
		}
		if(given.size() + suffix.size() + title.size() + nickname.size() + familyNickname.size() == 0 && !hasSurname)
			return null;

		final String kind = StringUtils.defaultString(FLEFRecordHelper.getChildValue(name, "type")).toLowerCase(Locale.ROOT);
		final String type = switch(kind){
			case "birth" -> "Birth Name";
			case "married" -> "Married Name";
			case "alias" -> "Also Known As";
			case "" -> "Unknown";
			default -> label(kind);
		};
		final StringBuilder sb = new StringBuilder("<name type=\"" + esc(type) + "\"" + (alternate? " alt=\"1\"": "") + ">");
		sb.append(element("first", String.join(" ", given))).append(surnames);
		sb.append(element("suffix", String.join(" ", suffix))).append(element("title", String.join(" ", title)))
			.append(element("nick", String.join(" ", nickname))).append(element("familynick", String.join(" ", familyNickname)));
		sb.append(date(validity(ExportDate.read(FLEFRecordHelper.findChild(name, "valid_from")),
			ExportDate.read(FLEFRecordHelper.findChild(name, "valid_to")))));
		if(!FLEFRecordHelper.findChildren(name, "cultural_norm").isEmpty())
			lost.merge("names", 1, Integer::sum);
		sb.append(noteRefs(name)).append(citationRefs(citationsOf(name)));
		return sb.append("</name>").toString();
	}

	/**
	 * An attribute: the ones that Gramps keeps as events (an occupation), and the ones that have a date or a place (an attribute of
	 * Gramps has neither) are written as an event whose reference is returned; the others are added to the attributes.
	 */
	private String attribute(final FLEFRecord attribute, final StringBuilder attributes){
		final String type = StringUtils.defaultString(FLEFRecordHelper.getChildValue(attribute, IndividualAttributeReader.TAG_TYPE))
			.toLowerCase(Locale.ROOT);
		final String value = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(attribute, IndividualAttributeReader.TAG_VALUE));
		final FLEFRecord place = FLEFRecordHelper.findChild(attribute, IndividualAttributeReader.TAG_PLACE);
		final ExportDate.Value date = validity(ExportDate.read(FLEFRecordHelper.findChild(attribute, IndividualAttributeReader.TAG_VALID_FROM)),
			ExportDate.read(FLEFRecordHelper.findChild(attribute, IndividualAttributeReader.TAG_VALID_TO)));
		String eventType = ATTRIBUTE_EVENTS.get(type);
		if(eventType == null && (place != null || date != null))
			eventType = ATTRIBUTE_EVENT_TYPES.getOrDefault(type, eventType(type));
		if(eventType != null){
			//the event needs a description to be taken back as an attribute
			String description = value;
			if(description == null && place != null)
				description = placeName(place);
			if(description == null)
				description = label(type.isEmpty()? "fact": type);
			final String handle = newEvent(eventType, date, place, description, null, attribute);
			return "<eventref hlink=\"" + handle + "\" role=\"Primary\"/>";
		}

		attributes.append("<attribute").append(priv(attribute)).append(" type=\"")
			.append(esc(ATTRIBUTE_TYPES.getOrDefault(type, label(type.isEmpty()? "fact": type)))).append("\" value=\"").append(esc(StringUtils.defaultString(value)))
			.append("\">").append(citationRefs(citationsOf(attribute))).append(noteRefs(attribute)).append("</attribute>");
		return "";
	}

	/** @return	The name of the place that a place citation says. */
	private String placeName(final FLEFRecord placeCitation){
		final String placeId = FLEFRecordHelper.getChildValue(placeCitation, "place");
		final FLEFRecord place = (placeId != null? model.getRecordById(placeId): null);
		return (place != null? PlaceReader.extractPrimaryName(place): StringUtils.trimToNull(FLEFRecordHelper.getChildValue(placeCitation, "original_text")));
	}

	/* ======================================================================
	 *                          Families
	 * ====================================================================== */

	private void writeFamily(final ExportView.Family family, final String handle){
		final FLEFRecord group = family.group();
		final StringBuilder sb = new StringBuilder();
		sb.append("<family handle=\"").append(handle).append("\" id=\"").append(id(handle)).append('"');
		if(group != null)
			sb.append(priv(group)).append(change(group));
		else
			sb.append(" change=\"0\"");
		sb.append('>');

		final FLEFRecord union = family.union();
		final String unionType = (union != null? RelationshipReader.extractType(union): null);
		sb.append("<rel type=\"").append(RelationshipReader.ENUM_TYPE_CIVIL_SPOUSE.equals(unionType)? "Civil Union"
			: (RelationshipReader.ENUM_TYPE_COHABITING_PARTNER.equals(unionType)? "Unmarried"
			: (union != null || !family.events().isEmpty()? "Married": "Unknown"))).append("\"/>");

		String husband = family.partnerA();
		String wife = family.partnerB();
		final SexType sexA = sexOf(husband);
		if(wife == null){
			if(sexA == SexType.FEMALE){
				wife = husband;
				husband = null;
			}
		}
		else if(sexA == SexType.FEMALE && sexOf(wife) != SexType.FEMALE){
			final String swap = husband;
			husband = wife;
			wife = swap;
		}
		if(husband != null && individualH.containsKey(husband))
			sb.append(ref("father", individualH.get(husband)));
		if(wife != null && individualH.containsKey(wife))
			sb.append(ref("mother", individualH.get(wife)));

		boolean hasMarriage = false;
		for(final ExportView.EventUse use : family.events()){
			sb.append("<eventref hlink=\"").append(eventHandle(use)).append("\" role=\"Family\"/>");
			hasMarriage |= EventReader.ENUM_TYPE_MARRIAGE.equals(use.type());
		}
		//the attributes of the family (a residence has a place and dates, that an attribute of Gramps has not)
		final StringBuilder attributes = new StringBuilder();
		if(group != null)
			for(final FLEFRecord attribute : groupAttributesOf(group.getId())){
				final String type = StringUtils.defaultString(FLEFRecordHelper.getChildValue(attribute, GroupAttributeReader.TAG_TYPE))
					.toLowerCase(Locale.ROOT);
				final String value = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(attribute, GroupAttributeReader.TAG_VALUE));
				final FLEFRecord place = FLEFRecordHelper.findChild(attribute, GroupAttributeReader.TAG_PLACE);
				final ExportDate.Value date = validity(ExportDate.read(FLEFRecordHelper.findChild(attribute, GroupAttributeReader.TAG_VALID_FROM)),
					ExportDate.read(FLEFRecordHelper.findChild(attribute, GroupAttributeReader.TAG_VALID_TO)));
				if(place != null || date != null){
					final String description = (value != null? value: (place != null? placeName(place): label(type)));
					sb.append("<eventref hlink=\"").append(newEvent(eventType(type), date, place, description, null, attribute))
						.append("\" role=\"Family\"/>");
				}
				else
					attributes.append("<attribute").append(priv(attribute)).append(" type=\"").append(esc(label(type.isEmpty()? "fact": type)))
						.append("\" value=\"").append(esc(StringUtils.defaultString(value))).append("\">")
						.append(citationRefs(citationsOf(attribute))).append(noteRefs(attribute)).append("</attribute>");
			}
		if(!hasMarriage && union != null){
			final ExportDate.Value from = ExportDate.read(FLEFRecordHelper.findChild(union, RelationshipReader.TAG_VALID_FROM));
			final boolean engagement = RelationshipReader.ENUM_TYPE_ENGAGED_PARTNER.equals(unionType);
			final boolean partnership = RelationshipReader.ENUM_TYPE_COHABITING_PARTNER.equals(unionType);
			if(from != null || engagement){
				final ExportDate.Value point = (from != null
					? new ExportDate.Value(ExportDate.Kind.POINT, (from.first() != null? from.first(): from.second()), null, null): null);
				final String event = newEvent((engagement? "Engagement": (partnership? "Cohabitation": "Marriage")), point, null, null, null, union);
				sb.append("<eventref hlink=\"").append(event).append("\" role=\"Family\"/>");
			}
		}
		if(group != null)
			sb.append(mediaRefs(group));
		for(final ExportView.ChildLink child : family.children()){
			final String childHandle = individualH.get(child.childId());
			if(childHandle == null)
				continue;

			//the relationship with the mother can be different from the one with the father
			final String motherRelation = relation(child.pedigreeFor(wife != null? wife: StringUtils.EMPTY), child);
			final String fatherRelation = relation(child.pedigreeFor(husband != null? husband: StringUtils.EMPTY), child);
			sb.append("<childref hlink=\"").append(childHandle).append("\" mrel=\"").append(motherRelation).append("\" frel=\"").append(fatherRelation)
				.append("\">");
			if(child.relationship() != null)
				sb.append(citationRefs(citationsOf(child.relationship()))).append(noteRefs(child.relationship()));
			sb.append("</childref>");
		}
		sb.append(attributes);
		if(group != null){
			sb.append(noteRefs(group));
			//(the name that the importer gives to a family is not a note)
			final String name = StringUtils.trimToNull(GroupReader.displayName(group));
			if(name != null && !FamilyNames.isGenerated(name))
				sb.append(newNote(name));
			sb.append(citationRefs(citationsOf(group)));
		}
		else if(union != null)
			sb.append(noteRefs(union)).append(citationRefs(citationsOf(union)));
		sb.append("</family>\n");
		families.append(sb);
	}

	private List<FLEFRecord> groupAttributesOf(final String groupId){
		if(groupAttributes == null){
			groupAttributes = new HashMap<>();
			for(final FLEFRecord attribute : model.getRecordsByType(GroupAttributeReader.TYPE)){
				final String group = FLEFRecordHelper.getChildValue(attribute, GroupAttributeReader.TAG_GROUP);
				if(group != null)
					groupAttributes.computeIfAbsent(group, key -> new ArrayList<>()).add(attribute);
			}
		}
		return groupAttributes.getOrDefault(groupId, List.of());
	}

	private static String relation(final ExportView.Pedigree pedigree, final ExportView.ChildLink child){
		return switch(pedigree){
			case BIRTH -> "Birth";
			case ADOPTED -> "Adopted";
			case FOSTER -> "Foster";
		};
	}

	private SexType sexOf(final String individualId){
		final FLEFRecord individual = model.getRecordById(individualId);
		return (individual != null? PreferredSex.of(individual, model): SexType.UNKNOWN);
	}

	/* ======================================================================
	 *                          Sources, repositories, media
	 * ====================================================================== */

	private void writeSource(final FLEFRecord source){
		final String handle = sourceH.get(source.getId());
		final StringBuilder sb = new StringBuilder();
		sb.append("<source handle=\"").append(handle).append("\" id=\"").append(id(handle)).append('"').append(priv(source))
			.append(change(source)).append('>');
		String title = null;
		String abbreviation = null;
		final List<String> extra = new ArrayList<>();
		for(final FLEFRecord structure : FLEFRecordHelper.findChildren(source, SourceReader.TAG_TITLE)){
			final String value = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(structure, SourceReader.TAG_TITLE_VALUE));
			if(value == null)
				continue;

			if(abbreviation == null && NameReader.ENUM_TYPE_ABBREVIATED.equals(FLEFRecordHelper.getChildValue(structure, "type")))
				abbreviation = value;
			else if(title == null)
				title = value;
			else
				extra.add(I18N.tf("export.source_note.alternative_title", value));
		}
		sb.append(element("stitle", (title != null? title: source.getId())));

		final List<String> authors = new ArrayList<>();
		for(final FLEFRecord author : FLEFRecordHelper.findChildren(source, SourceReader.TAG_AUTHOR))
			authors.add(agentText(author));
		authors.removeIf(StringUtils::isBlank);
		sb.append(element("sauthor", String.join(", ", authors)));
		sb.append(element("spubinfo", StringUtils.trimToNull(SourceReader.extractPublisher(source))));
		sb.append(element("sabbrev", abbreviation));

		final ExportDate.Value date = ExportDate.read(FLEFRecordHelper.findChild(source, SourceReader.TAG_DATE));
		if(date != null)
			extra.add(I18N.tf("export.source_note.date", describe(date)));
		final FLEFRecord place = FLEFRecordHelper.findChild(source, SourceReader.TAG_PLACE);
		if(place != null){
			final String placeId = FLEFRecordHelper.getChildValue(place, "place");
			final FLEFRecord record = (placeId != null? model.getRecordById(placeId): null);
			if(record != null)
				extra.add(I18N.tf("export.source_note.place", StringUtils.defaultString(PlaceReader.extractPrimaryName(record))));
		}
		for(final String derived : SourceReader.extractDerivedFromIds(source)){
			final FLEFRecord from = model.getRecordById(derived);
			if(from != null)
				extra.add(I18N.tf("export.source_note.derived_from", SourceReader.extractPrimaryTitle(from)));
		}
		if(!extra.isEmpty())
			sb.append(newNote(String.join("\n", extra)));
		sb.append(noteRefs(source));
		for(final FLEFRecord media : FLEFRecordHelper.findChildren(source, SourceReader.TAG_MEDIA))
			if(mediaH.containsKey(media.getValue()))
				sb.append(ref("objref", mediaH.get(media.getValue())));

		//what the source is, and its identifiers, are attributes of the source
		final String kind = StringUtils.trimToNull(SourceReader.extractKind(source));
		if(kind != null)
			sb.append("<srcattribute type=\"Type\" value=\"").append(esc(label(kind))).append("\"/>");
		for(final FLEFRecord identifier : FLEFRecordHelper.findChildren(source, SourceReader.TAG_IDENTIFIER)){
			final String value = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(identifier, "value"));
			if(value != null)
				sb.append("<srcattribute type=\"").append(esc(label(FLEFRecordHelper.getChildValue(identifier, "scheme")))).append("\" value=\"")
					.append(esc(value)).append("\"/>");
		}
		String medium = StringUtils.trimToNull(SourceReader.extractMediaType(source));
		for(final FLEFRecord citation : FLEFRecordHelper.findChildren(source, SourceReader.TAG_REPOSITORY)){
			final String repository = repositoryH.get(FLEFRecordHelper.getChildValue(citation, "repository"));
			if(repository == null)
				continue;

			String call = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(citation, "locator"));
			if(call == null)
				for(final FLEFRecord identifier : FLEFRecordHelper.findChildren(citation, "identifier"))
					if(call == null)
						call = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(identifier, "value"));
			sb.append("<reporef hlink=\"").append(repository).append('"').append(attr("callno", call))
				.append(attr("medium", (medium != null? label(medium): null))).append('>');
			medium = null;
			for(final String remark : ExtractReader.extractRemarks(citation))
				sb.append(newNote(remark));
			sb.append("</reporef>");
		}
		sb.append("</source>\n");
		sources.append(sb);
	}

	private String describe(final ExportDate.Value value){
		final StringBuilder sb = new StringBuilder();
		if(value.originalText() != null)
			return value.originalText();
		if(value.first() != null)
			sb.append(val(value.first()));
		if(value.second() != null)
			sb.append(sb.isEmpty()? "": " - ").append(val(value.second()));
		return sb.toString();
	}

	private String agentText(final FLEFRecord agent){
		final String individual = FLEFRecordHelper.getChildValue(agent, "individual");
		if(individual != null)
			return StringUtils.defaultString(IndividualReader.extractPrimaryFullname(model.getRecordById(individual)));
		final String group = FLEFRecordHelper.getChildValue(agent, "group");
		if(group != null){
			final FLEFRecord record = model.getRecordById(group);
			return (record != null? StringUtils.defaultString(GroupReader.extractPrimaryName(record)): "");
		}
		return StringUtils.defaultString(FLEFRecordHelper.getChildValue(agent, "text"));
	}

	private void writeRepository(final FLEFRecord repository){
		final String handle = repositoryH.get(repository.getId());
		final StringBuilder sb = new StringBuilder();
		sb.append("<repository handle=\"").append(handle).append("\" id=\"").append(id(handle)).append('"').append(priv(repository))
			.append(change(repository)).append('>');
		final List<String> names = RepositoryReader.extractNames(repository);
		sb.append(element("rname", (names.isEmpty()? repository.getId(): names.getFirst())));
		final String type = StringUtils.defaultString(RepositoryReader.extractType(repository)).toLowerCase(Locale.ROOT);
		sb.append("<type>").append(switch(type){
			case "library" -> "Library";
			case "archive" -> "Archive";
			case "church" -> "Church";
			case "cemetery" -> "Cemetery";
			case "website" -> "Web site";
			case "private_collection" -> "Safe";
			case "" -> "Unknown";
			default -> label(type);
		}).append("</type>");

		final StringBuilder urls = new StringBuilder();
		for(final FLEFRecord contact : FLEFRecordHelper.findChildren(repository, RepositoryReader.TAG_CONTACT)){
			final String value = StringUtils.trimToNull(ContactReader.extractValue(contact));
			if(value == null)
				continue;

			switch(StringUtils.defaultString(ContactReader.extractType(contact)).toLowerCase(Locale.ROOT)){
				case ContactReader.ENUM_TYPE_POSTAL -> sb.append("<address>").append(element("street", value)).append("</address>");
				case ContactReader.ENUM_TYPE_PHONE, ContactReader.ENUM_TYPE_MOBILE ->
					sb.append("<address>").append(element("phone", value)).append("</address>");
				case ContactReader.ENUM_TYPE_EMAIL -> urls.append("<url href=\"mailto:").append(esc(value)).append("\" type=\"E-mail\"/>");
				default -> urls.append("<url").append(attr("href", value)).append(" type=\"Web Home\"/>");
			}
		}
		sb.append(urls).append(noteRefs(repository));
		sb.append("</repository>\n");
		repositories.append(sb);
	}

	private void writeMedia(final FLEFRecord media){
		final String handle = mediaH.get(media.getId());
		final StringBuilder sb = new StringBuilder();
		sb.append("<object handle=\"").append(handle).append("\" id=\"").append(id(handle)).append('"').append(priv(media))
			.append(change(media)).append('>');
		final String uri = StringUtils.defaultString(MediaReader.extractUri(media));
		final String extension = StringUtils.lowerCase(StringUtils.substringAfterLast(StringUtils.substringBefore(uri, "?"), "."));
		sb.append("<file").append(attr("src", uri)).append(attr("mime", mime(extension, MediaReader.extractKind(media))))
			.append(attr("description", StringUtils.defaultString(MediaReader.extractDescription(media)))).append("/>");
		sb.append(noteRefs(media));
		sb.append(date(ExportDate.read(FLEFRecordHelper.findChild(media, MediaReader.TAG_DATE))));
		sb.append("</object>\n");
		objects.append(sb);
	}

	private static String mime(final String extension, final String kind){
		return switch(StringUtils.defaultString(extension)){
			case "jpg", "jpeg" -> "image/jpeg";
			case "png" -> "image/png";
			case "gif" -> "image/gif";
			case "tif", "tiff" -> "image/tiff";
			case "pdf" -> "application/pdf";
			case "txt" -> "text/plain";
			case "mp3" -> "audio/mpeg";
			case "wav" -> "audio/x-wav";
			case "mp4" -> "video/mp4";
			default -> switch(StringUtils.defaultString(kind)){
				case MediaReader.ENUM_KIND_IMAGE -> "image/jpeg";
				case MediaReader.ENUM_KIND_AUDIO -> "audio/mpeg";
				case MediaReader.ENUM_KIND_VIDEO -> "video/mp4";
				default -> "application/octet-stream";
			};
		};
	}

}
