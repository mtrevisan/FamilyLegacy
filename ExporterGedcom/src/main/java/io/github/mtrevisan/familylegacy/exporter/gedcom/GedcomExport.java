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
package io.github.mtrevisan.familylegacy.exporter.gedcom;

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
import io.github.mtrevisan.familylegacy.io.model.readers.CropReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EvidenceQualifiersReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ExtractReader;
import io.github.mtrevisan.familylegacy.io.model.readers.GeoCoordinate;
import io.github.mtrevisan.familylegacy.io.model.readers.GroupAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.GroupReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IdentityHypothesisReader;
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
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;


/** Writes a model as a GEDCOM file, one record at a time. */
final class GedcomExport{

	private static final Map<String, String> INDIVIDUAL_EVENT_TAGS = Map.ofEntries(
		Map.entry(EventReader.ENUM_TYPE_BIRTH, "BIRT"), Map.entry(EventReader.ENUM_TYPE_DEATH, "DEAT"),
		Map.entry(EventReader.ENUM_TYPE_BURIAL, "BURI"), Map.entry(EventReader.ENUM_TYPE_CREMATION, "CREM"),
		Map.entry(EventReader.ENUM_TYPE_ADOPTION, "ADOP"), Map.entry("baptism", "BAPM"), Map.entry("christening", "CHR"),
		Map.entry("bar_mitzvah", "BARM"), Map.entry("bat_mitzvah", "BASM"), Map.entry("blessing", "BLES"),
		Map.entry("adult_christening", "CHRA"), Map.entry("confirmation", "CONF"), Map.entry("first_communion", "FCOM"),
		Map.entry("ordination", "ORDN"), Map.entry(EventReader.ENUM_TYPE_NATURALIZATION, "NATU"),
		Map.entry(EventReader.ENUM_TYPE_EMIGRATION, "EMIG"), Map.entry(EventReader.ENUM_TYPE_IMMIGRATION, "IMMI"),
		Map.entry(EventReader.ENUM_TYPE_CENSUS, "CENS"), Map.entry(EventReader.ENUM_TYPE_PROBATE, "PROB"),
		Map.entry(EventReader.ENUM_TYPE_WILL, "WILL"), Map.entry(EventReader.ENUM_TYPE_GRADUATION, "GRAD"),
		Map.entry(EventReader.ENUM_TYPE_RETIREMENT, "RETI"));
	private static final Map<String, String> FAMILY_EVENT_TAGS = Map.ofEntries(
		Map.entry(EventReader.ENUM_TYPE_MARRIAGE, "MARR"), Map.entry(EventReader.ENUM_TYPE_DIVORCE, "DIV"),
		Map.entry(EventReader.ENUM_TYPE_DIVORCE_FILED, "DIVF"), Map.entry(EventReader.ENUM_TYPE_ANNULMENT, "ANUL"),
		Map.entry(EventReader.ENUM_TYPE_ENGAGEMENT, "ENGA"), Map.entry(EventReader.ENUM_TYPE_MARRIAGE_BANN, "MARB"),
		Map.entry(EventReader.ENUM_TYPE_MARRIAGE_CONTRACT, "MARC"), Map.entry(EventReader.ENUM_TYPE_MARRIAGE_LICENSE, "MARL"),
		Map.entry(EventReader.ENUM_TYPE_MARRIAGE_SETTLEMENT, "MARS"));
	private static final Map<String, String> ATTRIBUTE_TAGS = Map.ofEntries(
		Map.entry(IndividualAttributeReader.ENUM_TYPE_CASTE, "CAST"), Map.entry(IndividualAttributeReader.ENUM_TYPE_CHARACTERISTIC, "DSCR"),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_EDUCATION, "EDUC"), Map.entry(IndividualAttributeReader.ENUM_TYPE_NATIONAL_ID, "IDNO"),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_NATIONALITY, "NATI"),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_CHILDREN_COUNT, "NCHI"), Map.entry(IndividualAttributeReader.ENUM_TYPE_MARRIAGES_COUNT, "NMR"),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_OCCUPATION, "OCCU"), Map.entry(IndividualAttributeReader.ENUM_TYPE_POSSESSION, "PROP"),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_RELIGION, "RELI"), Map.entry(IndividualAttributeReader.ENUM_TYPE_RESIDENCE, "RESI"),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_TITLE, "TITL"));
	/** The type names that stand for the generic tag, written without a TYPE. */
	private static final Set<String> GENERIC_TYPES = Set.of("event", "fact");
	private static final Set<String> ALIAS_NAME_TYPES = Set.of(NameReader.ENUM_PERSONAL_TYPE_ALIAS, NameReader.ENUM_PERSONAL_TYPE_NICKNAME,
		NameReader.ENUM_PERSONAL_TYPE_PEN_NAME, NameReader.ENUM_PERSONAL_TYPE_ARTISTIC, NameReader.ENUM_PERSONAL_TYPE_ADAPTED,
		NameReader.ENUM_PERSONAL_TYPE_REGNAL, NameReader.ENUM_PERSONAL_TYPE_SLAVE_NAME);
	private static final Set<String> SURNAME_PARTS = Set.of(NameReader.ENUM_PART_TYPE_FAMILY, NameReader.ENUM_PART_TYPE_PATRONYMIC,
		NameReader.ENUM_PART_TYPE_MATRONYMIC, NameReader.ENUM_PART_TYPE_TOPONYMIC, NameReader.ENUM_PART_TYPE_LINEAGE,
		NameReader.ENUM_PART_TYPE_HOUSE, NameReader.ENUM_PART_TYPE_CLAN, NameReader.ENUM_PART_TYPE_TRIBAL, NameReader.ENUM_PART_TYPE_CASTE,
		NameReader.ENUM_PART_TYPE_FAMILY_NICKNAME);
	private static final Set<String> GIVEN_PARTS = Set.of(NameReader.ENUM_PART_TYPE_GIVEN, NameReader.ENUM_PART_TYPE_KUNYA,
		NameReader.ENUM_PART_TYPE_REGNAL, NameReader.ENUM_PART_TYPE_RELIGIOUS, NameReader.ENUM_PART_TYPE_POSTHUMOUS,
		NameReader.ENUM_PART_TYPE_OCCUPATIONAL);
	private static final Pattern RECORD_LINK = Pattern.compile("\\[([^\\]]*)\\]\\(flef:[^)\\s]+\\)");
	private static final DateTimeFormatter HEADER_DATE = DateTimeFormatter.ofPattern("d MMM uuuu", Locale.ENGLISH);
	private static final DateTimeFormatter HEADER_TIME = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT);

	/** The titles of the notes that the importer makes, by key, in the languages of the interface (the cache of {@link #titlesOf(String)}). */
	private static final Map<String, Set<String>> TITLES = new ConcurrentHashMap<>(8);


	private final FLEFModel model;
	private final ExportView view;
	private final ExportReport report;
	private final ExportOptions options;
	private final boolean version7;
	private final GedcomWriter w;
	private final FileExporter.ProgressListener progress;

	private final Map<String, String> individualX = new LinkedHashMap<>();
	private final Map<ExportView.Family, String> familyX = new LinkedHashMap<>();
	private final Map<String, String> sourceX = new LinkedHashMap<>();
	private final Map<String, String> repositoryX = new LinkedHashMap<>();
	private final Map<String, String> mediaX = new LinkedHashMap<>();
	/** The jurisdictions that contain a place, with the years in which each one is valid. */
	private final Map<String, List<PlaceLink>> placeParents = new HashMap<>();
	private final Set<String> placesWritten = new HashSet<>();
	private final Map<String, Integer> lost = new LinkedHashMap<>();
	private final boolean withSources;
	private Set<String> citedExtracts;
	private Map<String, List<FLEFRecord>> extractsBySource;
	private final Set<String> citedSources = new HashSet<>();
	/** The sources whose date cannot be written as the date of their citations (counted once). */
	private final Set<String> entryDatesLost = new HashSet<>();
	private Map<String, List<FLEFRecord>> groupAttributes;
	private Map<String, List<String>> aliases;
	/** The kind of marriage (civil or religious) of the family being written. */
	private String unionKind;
	private Map<String, List<Association>> associations;


	GedcomExport(final FLEFModel model, final ExportOptions options, final GedcomWriter writer, final boolean version7,
			final FileExporter.ProgressListener progress){
		this.model = model;
		this.options = options;
		this.version7 = version7;
		this.w = writer;
		this.progress = progress;
		view = ExportView.of(model);
		report = new ExportReport(model);
		withSources = (options.sources() != SourceLevel.NONE);
	}


	ExportReport write() throws IOException{
		assignXrefs();
		for(final FLEFRecord relationship : model.getRecordsByType(PlaceRelationshipReader.TYPE)){
			final String type = PlaceRelationshipReader.extractType(relationship);
			if(type != null && type.endsWith("_part_of")){
				final String child = FLEFRecordHelper.getChildValue(relationship, PlaceRelationshipReader.TAG_SUBJECT_PLACE);
				final String parent = FLEFRecordHelper.getChildValue(relationship, PlaceRelationshipReader.TAG_TARGET_PLACE);
				if(child != null && parent != null)
					placeParents.computeIfAbsent(child, key -> new ArrayList<>(1))
						.add(new PlaceLink(parent,
							yearOf(ExportDate.read(FLEFRecordHelper.findChild(relationship, PlaceRelationshipReader.TAG_VALID_FROM))),
							yearOf(ExportDate.read(FLEFRecordHelper.findChild(relationship, PlaceRelationshipReader.TAG_VALID_TO)))));
			}
		}

		progress.onProgress(-1, I18N.t("progress.export.header"));
		writeHeader();
		writeSubmitter();

		int done = 0;
		final int total = Math.max(1, individualX.size() + familyX.size() + sourceX.size());
		for(final FLEFRecord individual : model.getRecordsByType(IndividualReader.TYPE)){
			writeIndividual(individual);
			progress.onProgress((int)(90L * (++ done) / total), I18N.t("progress.export.individuals"));
		}
		for(final Map.Entry<ExportView.Family, String> entry : familyX.entrySet()){
			writeFamily(entry.getKey(), entry.getValue());
			progress.onProgress((int)(90L * (++ done) / total), I18N.t("progress.export.families"));
		}
		if(withSources){
			for(final FLEFRecord source : model.getRecordsByType(SourceReader.TYPE)){
				writeSource(source);
				progress.onProgress((int)(90L * (++ done) / total), I18N.t("progress.export.sources"));
			}
			for(final FLEFRecord repository : model.getRecordsByType(RepositoryReader.TYPE))
				writeRepository(repository);
		}
		if(options.includeMedia())
			for(final FLEFRecord media : model.getRecordsByType(MediaReader.TYPE))
				writeMedia(media);
		w.line(0, GedcomTags.TRLR);

		finish();
		return report;
	}

	private void assignXrefs(){
		int index = 0;
		for(final FLEFRecord individual : model.getRecordsByType(IndividualReader.TYPE))
			individualX.put(individual.getId(), "I" + (++ index));
		index = 0;
		for(final ExportView.Family family : view.families())
			familyX.put(family, "F" + (++ index));
		if(withSources){
			index = 0;
			for(final FLEFRecord source : model.getRecordsByType(SourceReader.TYPE))
				sourceX.put(source.getId(), "S" + (++ index));
			index = 0;
			for(final FLEFRecord repository : model.getRecordsByType(RepositoryReader.TYPE))
				repositoryX.put(repository.getId(), "R" + (++ index));
		}
		if(options.includeMedia()){
			index = 0;
			for(final FLEFRecord media : model.getRecordsByType(MediaReader.TYPE))
				mediaX.put(media.getId(), "O" + (++ index));
		}
	}

	private void finish(){
		report.exported(ExportCategory.INDIVIDUALS, individualX.size());
		report.total(ExportCategory.FAMILIES, familyX.size());
		report.exported(ExportCategory.FAMILIES, familyX.size());
		int groups = 0;
		for(final ExportView.Family family : familyX.keySet())
			if(family.group() != null)
				groups ++;
		report.exported(ExportCategory.GROUPS, groups);
		report.exported(ExportCategory.PLACES, placesWritten.size());
		report.exported(ExportCategory.EVENTS, view.ownedEvents());
		if(withSources){
			report.exported(ExportCategory.SOURCES, sourceX.size());
			report.exported(ExportCategory.REPOSITORIES, repositoryX.size());
		}
		else{
			report.exclude(ExportCategory.SOURCES);
			report.exclude(ExportCategory.REPOSITORIES);
		}
		if(options.includeMedia())
			report.exported(ExportCategory.MEDIA, mediaX.size());
		else
			report.exclude(ExportCategory.MEDIA);

		countRelationshipsNotWritten();
		final String[][] messages = {
			{"contradicting", "export.warning.contradicting"}, {"names", "export.warning.name_details"}, {"media_details", "export.warning.media_details"},
			{"phrases", "export.warning.date_phrases"}, {"citations", "export.warning.duplicate_citations"}, {"steps", "export.warning.step_children"},
			{"relationships", "export.warning.relationships"}, {"groups", "export.warning.groups"},
			{"place_eras", "export.warning.place_eras"}};
		lost.merge("steps", view.stepChildren(), Integer::sum);
		for(final String[] message : messages){
			final int count = lost.getOrDefault(message[0], 0);
			if(count > 0)
				report.warn(I18N.tf(message[1], count));
		}
	}

	/** The relationships that are neither a parent-child nor a partner (they are the memberships and associations) and the groups that are not families. */
	private void countRelationshipsNotWritten(){
		int others = 0;
		for(final FLEFRecord relationship : model.getRecordsByType(RelationshipReader.TYPE)){
			final String type = RelationshipReader.extractType(relationship);
			final boolean written = (RelationshipReader.isTypeAssociate(type)
				&& FLEFRecordHelper.getChildValue(relationship, RelationshipReader.TAG_SUBJECT_INDIVIDUAL) != null
				&& FLEFRecordHelper.getChildValue(relationship, RelationshipReader.TAG_TARGET_INDIVIDUAL) != null);
			if(!written && !RelationshipReader.isTypeChild(type) && !RelationshipReader.isTypePartner(type) && !RelationshipReader.isTypeGroupMember(type))
				others ++;
		}
		lost.merge("relationships", others, Integer::sum);
		int groups = 0;
		for(final FLEFRecord group : model.getRecordsByType(GroupReader.TYPE))
			if(!GroupReader.ENUM_TYPE_FAMILY.equalsIgnoreCase(GroupReader.extractType(group)))
				groups ++;
		lost.merge("groups", groups, Integer::sum);
	}

	/* ======================================================================
	 *                          Header, submitter
	 * ====================================================================== */

	private void writeHeader() throws IOException{
		w.line(0, GedcomTags.HEAD);
		w.line(1, GedcomTags.GEDC);
		w.verbatim(2, GedcomTags.VERS, (version7? "7.0": "5.5.1"));
		if(!version7)
			w.verbatim(2, GedcomTags.FORM, "LINEAGE-LINKED");
		if(!version7)
			w.verbatim(1, GedcomTags.CHAR, "UTF-8");
		w.line(1, GedcomTags.SOUR, "FamilyLegacy");
		final LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
		w.verbatim(1, GedcomTags.DATE, now.format(HEADER_DATE).toUpperCase(Locale.ROOT));
		w.verbatim(2, GedcomTags.TIME, now.format(HEADER_TIME));
		w.pointer(1, GedcomTags.SUBM, "U1");
		final String copyright = FLEFRecordHelper.getChildValue(model.getHeader(), "copyright");
		if(StringUtils.isNotBlank(copyright))
			w.line(1, GedcomTags.COPR, copyright);
		final String scope = FLEFRecordHelper.getChildValue(model.getHeader(), "scope");
		if(StringUtils.isNotBlank(scope))
			w.line(1, GedcomTags.NOTE, scope);
	}

	private void writeSubmitter() throws IOException{
		w.record("U1", GedcomTags.SUBM);
		String name = null;
		final List<FLEFRecord> contacts = new ArrayList<>();
		for(final FLEFRecord submitter : FLEFRecordHelper.findChildren(model.getHeader(), "submitter"))
			contacts.addAll(FLEFRecordHelper.findChildren(submitter, "contact"));
		for(final FLEFRecord contact : contacts){
			final String contactName = FLEFRecordHelper.getChildValue(contact, ContactReader.TAG_NAME_VALUE);
			if(name == null && StringUtils.isNotBlank(contactName))
				name = contactName;
		}
		w.line(1, GedcomTags.NAME, StringUtils.defaultIfBlank(name, I18N.t("export.gedcom.submitter_unknown")));
		writeContacts(1, contacts);
	}

	/** Writes the contacts: a postal address, phone numbers, e-mail addresses, web pages. */
	private void writeContacts(final int level, final List<FLEFRecord> contacts) throws IOException{
		for(final FLEFRecord contact : contacts){
			final String value = StringUtils.trimToNull(ContactReader.extractValue(contact));
			if(value == null)
				continue;

			final String type = StringUtils.defaultString(ContactReader.extractType(contact)).toLowerCase(Locale.ROOT);
			switch(type){
				case ContactReader.ENUM_TYPE_POSTAL -> w.line(level, GedcomTags.ADDR, value);
				case ContactReader.ENUM_TYPE_EMAIL -> w.line(level, GedcomTags.EMAIL, value);
				case ContactReader.ENUM_TYPE_FAX -> w.line(level, GedcomTags.FAX, value);
				case ContactReader.ENUM_TYPE_WEBSITE, ContactReader.ENUM_TYPE_BLOG, ContactReader.ENUM_TYPE_SOCIAL -> w.line(level, GedcomTags.WWW, value);
				case ContactReader.ENUM_TYPE_PHONE, ContactReader.ENUM_TYPE_MOBILE -> w.line(level, GedcomTags.PHON, value);
				default -> w.line(level, GedcomTags.NOTE, (type.isEmpty()? "": type + ": ") + value);
			}
		}
	}

	/* ======================================================================
	 *                          Individuals
	 * ====================================================================== */

	private void writeIndividual(final FLEFRecord individual) throws IOException{
		final String id = individual.getId();
		w.record(individualX.get(id), GedcomTags.INDI);
		writeRestriction(1, individual);
		final List<FLEFRecord> familyNicknames = new ArrayList<>();
		for(final FLEFRecord name : FLEFRecordHelper.findChildren(individual, IndividualReader.TAG_NAME)){
			if(isFamilyNickname(name))
				familyNicknames.add(name);
			else
				writeName(name);
		}
		final SexType sex = PreferredSex.of(individual, model);
		if(sex != SexType.UNKNOWN)
			w.verbatim(1, GedcomTags.SEX, (sex == SexType.MALE? GedcomTags.SEX_MALE: GedcomTags.SEX_FEMALE));

		for(final ExportView.EventUse use : view.eventsOf(id)){
			//an event of more individuals is written once, under the first one, the others are associated to it
			final List<FLEFRecord> together = new ArrayList<>();
			final Set<String> seen = new HashSet<>();
			for(final FLEFRecord participation : use.principals()){
				final String other = participantOf(participation);
				if(other != null && individualX.containsKey(other) && seen.add(other))
					together.add(participation);
			}
			if(!together.isEmpty() && !id.equals(participantOf(together.getFirst())))
				continue;

			together.removeIf(participation -> id.equals(participantOf(participation)));
			writeEvent(1, use, false, roleOf(use, id), together, ageOf(use, id));
		}
		for(final FLEFRecord attribute : view.attributesOf(id))
			writeAttribute(attribute);

		for(final ExportView.Family family : view.familiesAsChild(id)){
			w.pointer(1, GedcomTags.FAMC, familyX.get(family));
			for(final ExportView.ChildLink link : family.children())
				if(link.childId().equals(id) && link.pedigree() != ExportView.Pedigree.BIRTH)
					w.verbatim(2, GedcomTags.PEDI, (version7? link.pedigree().name(): link.pedigree().name().toLowerCase(Locale.ROOT)));
		}
		for(final ExportView.Family family : view.familiesAsPartner(id))
			w.pointer(1, GedcomTags.FAMS, familyX.get(family));

		for(final String alias : aliasesOf(id)){
			final String xref = individualX.get(alias);
			if(xref != null)
				w.pointer(1, GedcomTags.ALIA, xref);
		}
		for(final FLEFRecord name : familyNicknames)
			writeFamilyNickname(name);
		writeAssociations(id);
		writeCitations(1, citationsOf(individual));
		writeNotes(1, individual);
		writeMediaLinks(1, individual);
		writeChange(1, individual);
	}

	/** @return	The individuals that an identity hypothesis says are the same person as the given one (written on the first one only). */
	private List<String> aliasesOf(final String individualId){
		if(aliases == null){
			aliases = new HashMap<>();
			for(final FLEFRecord hypothesis : model.getRecordsByType(IdentityHypothesisReader.TYPE)){
				final List<String> identities = new ArrayList<>();
				for(final FLEFRecord identity : FLEFRecordHelper.findChildren(hypothesis, IdentityHypothesisReader.TAG_IDENTITY)){
					final String id = FLEFRecordHelper.getChildValue(identity, IdentityHypothesisReader.TAG_IDENTITY_INDIVIDUAL);
					if(id != null)
						identities.add(id);
				}
				for(int i = 1; i < identities.size(); i ++)
					aliases.computeIfAbsent(identities.getFirst(), key -> new ArrayList<>()).add(identities.get(i));
			}
		}
		return aliases.getOrDefault(individualId, List.of());
	}

	/** Writes the associations of a person (the relationships that are neither a parent-child nor a partner): {@code ASSO} with the role. */
	private void writeAssociations(final String individualId) throws IOException{
		if(associations == null){
			//an association is written by the individual it is about: the target if that is an individual (the associate is the subject), else
			//the subject if the target is a family
			associations = new HashMap<>();
			final Map<String, String> familyOfGroup = new HashMap<>();
			for(final Map.Entry<ExportView.Family, String> entry : familyX.entrySet())
				if(entry.getKey().group() != null)
					familyOfGroup.put(entry.getKey().group().getId(), entry.getValue());
			for(final FLEFRecord relationship : model.getRecordsByType(RelationshipReader.TYPE)){
				if(!RelationshipReader.isTypeAssociate(RelationshipReader.extractType(relationship)))
					continue;

				final String targetIndividual = FLEFRecordHelper.getChildValue(relationship, RelationshipReader.TAG_TARGET_INDIVIDUAL);
				final String subjectIndividual = FLEFRecordHelper.getChildValue(relationship, RelationshipReader.TAG_SUBJECT_INDIVIDUAL);
				final String targetGroup = FLEFRecordHelper.getChildValue(relationship, RelationshipReader.TAG_TARGET_GROUP);
				if(targetIndividual != null && subjectIndividual != null && individualX.containsKey(subjectIndividual))
					associations.computeIfAbsent(targetIndividual, key -> new ArrayList<>())
						.add(new Association(relationship, individualX.get(subjectIndividual), false));
				else if(subjectIndividual != null && targetGroup != null && familyOfGroup.containsKey(targetGroup))
					associations.computeIfAbsent(subjectIndividual, key -> new ArrayList<>())
						.add(new Association(relationship, familyOfGroup.get(targetGroup), true));
			}
		}
		for(final Association association : associations.getOrDefault(individualId, List.of())){
			final FLEFRecord relationship = association.relationship();
			final String role = StringUtils.trimToNull(RelationshipReader.extractRole(relationship));
			if(association.family()){
				//ASSO must point to an individual: an association with a family is written as a note (and counted as not written)
				w.line(1, GedcomTags.NOTE, familyAssociationNote(association.xref(), role));
				continue;
			}
			w.pointer(1, GedcomTags.ASSO, association.xref());
			if(version7){
				w.verbatim(2, GedcomTags.ROLE, GedcomTags.OTHER);
				if(role != null)
					w.line(3, GedcomTags.PHRASE, role);
			}
			else
				w.line(2, GedcomTags.RELA, StringUtils.defaultIfBlank(role, RelationshipReader.ENUM_TYPE_ASSOCIATE));
			writeCitations(2, citationsOf(relationship), RelationshipReader.ENUM_TYPE_ASSOCIATE.toUpperCase(Locale.ROOT));
			writeNotes(2, relationship);
		}
	}

	/** @return	The text of the note that stands for an association with a family (ASSO cannot point to one). */
	static String familyAssociationNote(final String familyXref, final String role){
		return I18N.tf("export.gedcom.association_family", familyXref) + (role != null? ": " + role: "");
	}

	/** An association of a person: the relationship and the reference of the record it points to. */
	private record Association(FLEFRecord relationship, String xref, boolean family){}

	/** @return	Whether the name is a nickname of the whole family (it is written as a fact, as the files that have it do). */
	private static boolean isFamilyNickname(final FLEFRecord name){
		final List<FLEFRecord> parts = FLEFRecordHelper.findChildren(name, NameReader.TAG_PART);
		boolean onlyNicknames = !parts.isEmpty();
		for(final FLEFRecord part : parts){
			final String type = FLEFRecordHelper.getChildValue(part, NameReader.TAG_PART_TYPE);
			if(NameReader.ENUM_PART_TYPE_FAMILY_NICKNAME.equals(type))
				return true;
			onlyNicknames &= NameReader.ENUM_PART_TYPE_NICKNAME.equals(type);
		}
		//a nickname that held for a period has no place in a NAME structure: it is written as a fact, that has a date
		return (onlyNicknames && (FLEFRecordHelper.findChild(name, NameReader.TAG_VALID_FROM) != null
			|| FLEFRecordHelper.findChild(name, NameReader.TAG_VALID_TO) != null));
	}

	private void writeFamilyNickname(final FLEFRecord name) throws IOException{
		final List<String> values = new ArrayList<>();
		for(final FLEFRecord part : FLEFRecordHelper.findChildren(name, NameReader.TAG_PART)){
			final String value = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(part, NameReader.TAG_PART_VALUE));
			if(value != null)
				values.add(value + phoneticOf(part));
		}
		final boolean family = FLEFRecordHelper.findChildren(name, NameReader.TAG_PART).stream()
			.anyMatch(part -> NameReader.ENUM_PART_TYPE_FAMILY_NICKNAME.equals(FLEFRecordHelper.getChildValue(part, NameReader.TAG_PART_TYPE)));
		w.line(1, GedcomTags.EVEN, String.join(" ", values));
		w.line(2, GedcomTags.TYPE, (family? "Family nickname": "Nickname"));
		writeDate(2, validity(ExportDate.read(FLEFRecordHelper.findChild(name, NameReader.TAG_VALID_FROM)),
			ExportDate.read(FLEFRecordHelper.findChild(name, NameReader.TAG_VALID_TO))));
		writeCitations(2, citationsOf(name));
		writeNotes(2, name);
	}

	/** @return	The IPA pronunciation of a name part, with a leading space ({@code " /ˈmi.ljo/"}), or an empty string. */
	private static String phoneticOf(final FLEFRecord part){
		for(final FLEFRecord variant : FLEFRecordHelper.findChildren(part, NameReader.TAG_PART_VARIANT)){
			final String value = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(variant, "phonetic.value"));
			if(value != null)
				return " " + value;
		}
		return "";
	}

	private void writeName(final FLEFRecord name) throws IOException{
		final List<String> prefix = new ArrayList<>();
		final List<String> given = new ArrayList<>();
		final List<String> surnamePrefix = new ArrayList<>();
		final List<String> surname = new ArrayList<>();
		final List<String> suffix = new ArrayList<>();
		final List<String> nickname = new ArrayList<>();
		for(final FLEFRecord part : FLEFRecordHelper.findChildren(name, NameReader.TAG_PART)){
			final String type = StringUtils.defaultString(FLEFRecordHelper.getChildValue(part, NameReader.TAG_PART_TYPE)).toLowerCase(Locale.ROOT);
			final String value = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(part, NameReader.TAG_PART_VALUE));
			if(value == null)
				continue;

			if(type.equals(NameReader.ENUM_PART_TYPE_TITLE) || type.equals(NameReader.ENUM_PART_TYPE_PREFIX))
				prefix.add(value);
			else if(type.equals(NameReader.ENUM_PART_TYPE_SUFFIX) || type.equals(NameReader.ENUM_PART_TYPE_GENERATION))
				suffix.add(value);
			else if(type.equals(NameReader.ENUM_PART_TYPE_NICKNAME))
				nickname.add(value + phoneticOf(part));
			else if(type.equals(NameReader.ENUM_PART_TYPE_FAMILY_PREFIX))
				surnamePrefix.add(value);
			else if(SURNAME_PARTS.contains(type))
				surname.add(value);
			else
				given.add(value);
			if(!FLEFRecordHelper.findChildren(part, NameReader.TAG_PART_VARIANT).isEmpty()
					&& !(type.equals(NameReader.ENUM_PART_TYPE_NICKNAME) && !phoneticOf(part).isEmpty()))
				lost.merge("names", 1, Integer::sum);
		}
		if(prefix.size() + given.size() + surname.size() + surnamePrefix.size() + suffix.size() == 0 && nickname.isEmpty())
			return;

		final String givenText = String.join(" ", given);
		final String surnameText = String.join(" ", surnamePrefix) + (surnamePrefix.isEmpty() || surname.isEmpty()? "": " ") + String.join(" ", surname);
		final StringBuilder sb = new StringBuilder();
		sb.append(StringUtils.trim(String.join(" ", prefix) + " " + withoutSlash(givenText)));
		sb.append(" /").append(withoutSlash(surnameText)).append('/');
		if(!suffix.isEmpty())
			sb.append(' ').append(withoutSlash(String.join(" ", suffix)));
		w.line(1, GedcomTags.NAME, sb.toString().trim());

		writeNameType(StringUtils.defaultString(FLEFRecordHelper.getChildValue(name, NameReader.TAG_TYPE)).toLowerCase(Locale.ROOT));
		if(!prefix.isEmpty())
			w.line(2, GedcomTags.NPFX, String.join(" ", prefix));
		if(!given.isEmpty())
			//the given names (and the nicknames) are a list separated by commas: each one comes back as a part of its own
			w.line(2, GedcomTags.GIVN, String.join(", ", given));
		if(!nickname.isEmpty())
			w.line(2, GedcomTags.NICK, String.join(", ", nickname));
		if(!surnamePrefix.isEmpty())
			w.line(2, GedcomTags.SPFX, String.join(" ", surnamePrefix));
		if(!surname.isEmpty())
			w.line(2, GedcomTags.SURN, String.join(" ", surname));
		if(!suffix.isEmpty())
			w.line(2, GedcomTags.NSFX, String.join(" ", suffix));
		writeCitations(2, citationsOf(name));
		writeNotes(2, name);
		if(FLEFRecordHelper.findChild(name, NameReader.TAG_VALID_FROM) != null || FLEFRecordHelper.findChild(name, NameReader.TAG_VALID_TO) != null
				|| !FLEFRecordHelper.findChildren(name, NameReader.TAG_CULTURAL_NORM).isEmpty())
			lost.merge("names", 1, Integer::sum);
	}

	/** @return	The text of a part of the name line, where a slash would end the surname (the GIVN and SURN lines keep it). */
	private static String withoutSlash(final String text){
		return text.replace('/', ' ');
	}

	/** @return	The value of NAME.TYPE: the enumeration of GEDCOM 7.0 is uppercase ({@code MAIDEN}), the one of 5.5.1 lowercase. */
	private String nameTypeValue(final String type){
		return (version7? type.toUpperCase(Locale.ROOT): type);
	}

	private void writeNameType(final String type) throws IOException{
		if(type.isEmpty())
			return;

		if(type.equals(NameReader.ENUM_PERSONAL_TYPE_BIRTH) || type.equals(NameReader.ENUM_PERSONAL_TYPE_MAIDEN)
				|| type.equals(NameReader.ENUM_PERSONAL_TYPE_MARRIED) || type.equals(NameReader.ENUM_PERSONAL_TYPE_IMMIGRANT))
			w.verbatim(2, GedcomTags.TYPE, nameTypeValue(type));
		else if(ALIAS_NAME_TYPES.contains(type) || (!version7 && type.equals(NameReader.ENUM_PERSONAL_TYPE_PROFESSIONAL)))
			w.verbatim(2, GedcomTags.TYPE, nameTypeValue("aka"));
		else if(version7 && type.equals(NameReader.ENUM_PERSONAL_TYPE_PROFESSIONAL))
			w.verbatim(2, GedcomTags.TYPE, nameTypeValue(NameReader.ENUM_PERSONAL_TYPE_PROFESSIONAL));
		else if(version7){
			w.verbatim(2, GedcomTags.TYPE, GedcomTags.OTHER);
			w.line(3, GedcomTags.PHRASE, type);
		}
		else
			w.line(2, GedcomTags.TYPE, type);
	}

	/* ======================================================================
	 *                          Events and attributes
	 * ====================================================================== */

	/**
	 * @return	The role of the individual in an event that has no principal (a deed with a grantor): the event is written as the one of the
	 * 	individual, and the role is stated by its citations. {@code null} if the individual is a principal.
	 */
	private static String roleOf(final ExportView.EventUse use, final String individualId){
		for(final FLEFRecord participation : use.principals()){
			final String individual = FLEFRecordHelper.getChildValue(participation, EventParticipationReader.TAG_PARTICIPANT + "."
				+ EventParticipationReader.TAG_PARTICIPANT_INDIVIDUAL);
			final String role = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(participation, EventParticipationReader.TAG_ROLE));
			if(individualId.equals(individual) && role != null && !EventParticipationReader.ENUM_ROLE_PRINCIPAL.equalsIgnoreCase(role))
				return role;
		}
		return null;
	}

	/** @return	The age of the individual at the event, kept by the importer as a note of the participation, {@code null} if there is none. */
	private static String ageOf(final ExportView.EventUse use, final String individualId){
		final Set<String> title = titlesOf("import.gedcom.title.age");
		for(final FLEFRecord participation : use.principals()){
			if(!individualId.equals(participantOf(participation)))
				continue;

			for(final FLEFRecord note : FLEFRecordHelper.findChildren(participation, NoteReader.TAG_NOTE))
				if(title.contains(FLEFRecordHelper.getChildValue(note, NoteReader.TAG_TITLE)))
					return StringUtils.trimToNull(NoteReader.extractText(note));
		}
		return null;
	}

	private static String participantOf(final FLEFRecord participation){
		return FLEFRecordHelper.getChildValue(participation, EventParticipationReader.TAG_PARTICIPANT + "."
			+ EventParticipationReader.TAG_PARTICIPANT_INDIVIDUAL);
	}

	private void writeEvent(final int level, final ExportView.EventUse use, final boolean family) throws IOException{
		writeEvent(level, use, family, null, List.of(), null);
	}

	/**
	 * @param role	The role of the individual in the event, if it is not the principal one (the citations state it).
	 * @param together	The participations of the other individuals the event is about, associated to it.
	 * @param age	The age of the individual at the event, as the file said it, {@code null} if it is not known.
	 */
	private void writeEvent(final int level, final ExportView.EventUse use, final boolean family, final String role,
			final List<FLEFRecord> together, final String age) throws IOException{
		final FLEFRecord event = use.event();
		final String type = use.type();
		final String tag = (family? FAMILY_EVENT_TAGS.get(type): INDIVIDUAL_EVENT_TAGS.get(type));
		final boolean standard = (tag != null);
		final String description = StringUtils.trimToNull(EventReader.extractDescription(event));

		final GedcomDates.Text date = GedcomDates.format(ExportDate.read(FLEFRecordHelper.findChild(event, EventReader.TAG_DATE)), version7);
		final FLEFRecord place = FLEFRecordHelper.findChild(event, EventReader.TAG_PLACE);
		final String cause = StringUtils.trimToNull(EventReader.extractCauseReason(event));
		final List<FLEFRecord> citations = citationsOf(event);
		final boolean details = date != null || place != null || description != null || cause != null || !citations.isEmpty()
			|| !use.others().isEmpty() || !together.isEmpty() || FLEFRecordHelper.findChild(event, EventReader.TAG_NOTE) != null || !standard;

		if(standard){
			if(details)
				w.line(level, tag);
			else
				w.verbatim(level, tag, "Y");
		}
		else{
			w.line(level, GedcomTags.EVEN, description);
			if(!GENERIC_TYPES.contains(type) && !type.isEmpty())
				w.line(level + 1, GedcomTags.TYPE, Strings.CS.replace(type, "_", " "));
		}
		if(standard && description != null)
			w.line(level + 1, GedcomTags.TYPE, description);
		writeDate(level + 1, date);
		if(place != null)
			writePlace(level + 1, place, ExportDate.read(FLEFRecordHelper.findChild(event, EventReader.TAG_DATE)));
		if(cause != null)
			w.line(level + 1, GedcomTags.CAUS, cause);
		writeRestriction(level + 1, event);
		if(age != null)
			w.line(level + 1, GedcomTags.AGE, age);
		for(final FLEFRecord participation : use.others())
			writeAssociate(level + 1, participation);
		for(final FLEFRecord participation : together)
			writeAssociate(level + 1, participation);
		writeCitations(level + 1, citations, citedTagOf(tag, type), role);
		writeNotes(level + 1, event);
		writeMediaLinks(level + 1, event);
	}

	private void writeAssociate(final int level, final FLEFRecord participation) throws IOException{
		final String individual = FLEFRecordHelper.getChildValue(participation, EventParticipationReader.TAG_PARTICIPANT + "."
			+ EventParticipationReader.TAG_PARTICIPANT_INDIVIDUAL);
		final String xref = individualX.get(individual);
		if(xref == null)
			return;

		final String role = StringUtils.defaultIfBlank(FLEFRecordHelper.getChildValue(participation, EventParticipationReader.TAG_ROLE),
			EventParticipationReader.ENUM_ROLE_PRINCIPAL).toLowerCase(Locale.ROOT);
		w.pointer(level, GedcomTags.ASSO, xref);
		if(!version7)
			w.line(level + 1, GedcomTags.RELA, Strings.CS.replace(role, "_", " "));
		else
			switch(role){
				case EventParticipationReader.ENUM_ROLE_WITNESS -> w.verbatim(level + 1, GedcomTags.ROLE, GedcomTags.WITN);
				case EventParticipationReader.ENUM_ROLE_OFFICIANT -> w.verbatim(level + 1, GedcomTags.ROLE, GedcomTags.OFFICIATOR);
				default -> {
					w.verbatim(level + 1, GedcomTags.ROLE, GedcomTags.OTHER);
					w.line(level + 2, GedcomTags.PHRASE, Strings.CS.replace(role, "_", " "));
				}
			}
		writeCitations(level + 1, citationsOf(participation));
		writeNotes(level + 1, participation);
	}

	private void writeAttribute(final FLEFRecord attribute) throws IOException{
		final String type = StringUtils.defaultString(FLEFRecordHelper.getChildValue(attribute, IndividualAttributeReader.TAG_TYPE))
			.toLowerCase(Locale.ROOT);
		final String value = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(attribute, IndividualAttributeReader.TAG_VALUE));
		final String tag = ATTRIBUTE_TAGS.get(type);
		if(tag != null)
			w.line(1, tag, value);
		else{
			w.line(1, GedcomTags.FACT, value);
			if(!GENERIC_TYPES.contains(type) && !type.isEmpty())
				w.line(2, GedcomTags.TYPE, Strings.CS.replace(type, "_", " "));
		}

		final ExportDate.Value from = ExportDate.read(FLEFRecordHelper.findChild(attribute, IndividualAttributeReader.TAG_VALID_FROM));
		final ExportDate.Value to = ExportDate.read(FLEFRecordHelper.findChild(attribute, IndividualAttributeReader.TAG_VALID_TO));
		writeDate(2, validity(from, to));
		final FLEFRecord place = FLEFRecordHelper.findChild(attribute, IndividualAttributeReader.TAG_PLACE);
		if(place != null)
			writePlace(2, place, from);
		writeRestriction(2, attribute);
		writeCitations(2, citationsOf(attribute), citedTagOf(tag, type));
		writeNotes(2, attribute);
	}

	/** The date of a fact that held between two dates: from the start to the end (the same date at both ends is a single date). */
	private GedcomDates.Text validity(final ExportDate.Value from, final ExportDate.Value to){
		if(from == null && to == null)
			return null;

		//a fact that was true before, after or between dates (what the importer makes of BEF, AFT and BET): the bounds say it as it is
		final boolean fromBounded = (from == null || from.kind() == ExportDate.Kind.BOUNDED);
		final boolean toBounded = (to == null || to.kind() == ExportDate.Kind.BOUNDED);
		if(fromBounded && toBounded){
			final ExportDate.Single notBefore = (to != null && to.first() != null? to.first(): (from != null? from.first(): null));
			final ExportDate.Single notAfter = (from != null && from.second() != null? from.second(): (to != null? to.second(): null));
			if(notBefore != null || notAfter != null)
				return GedcomDates.format(new ExportDate.Value(ExportDate.Kind.BOUNDED, notBefore, notAfter, null), version7);
		}

		final ExportDate.Single start = (from != null? (from.first() != null? from.first(): from.second()): null);
		final ExportDate.Single end = (to != null? (to.second() != null? to.second(): to.first()): null);
		if(start != null && start.equals(end))
			return GedcomDates.format(new ExportDate.Value(ExportDate.Kind.POINT, start, null, null), version7);
		return GedcomDates.format(new ExportDate.Value(ExportDate.Kind.SPANNING, start, end, null), version7);
	}

	private void writeDate(final int level, final GedcomDates.Text date) throws IOException{
		if(date == null)
			return;

		if(date.text() != null){
			w.verbatim(level, GedcomTags.DATE, date.text());
			if(date.phrase() != null)
				w.line(level + 1, GedcomTags.PHRASE, date.phrase());
			if(date.text().startsWith("("))
				lost.merge("phrases", 1, Integer::sum);
		}
		if(date.note() != null){
			w.line(level, GedcomTags.NOTE, date.note());
			lost.merge("phrases", 1, Integer::sum);
		}
	}

	/** A jurisdiction that contains a place: the years in which it is valid are {@code null} if it is not known when it began or ended. */
	private record PlaceLink(String parent, Integer from, Integer to){

		boolean contains(final int year){
			return ((from == null || from <= year) && (to == null || year <= to));
		}
	}


	/** @return	The year of a date (the first one it says), {@code null} if there is none. */
	private static Integer yearOf(final ExportDate.Value date){
		if(date == null)
			return null;

		final ExportDate.Single single = (date.first() != null? date.first(): date.second());
		return (single != null? (single.bce()? -single.year(): single.year()): null);
	}

	/**
	 * The jurisdiction that contains a place when something happened: the one valid in that year, or, if the date is not known, the only
	 * one the place has. When the choice is a guess, the loss is counted.
	 *
	 * @param placeId	The place.
	 * @param year	The year of the event, {@code null} if it has no date.
	 * @return	The container, {@code null} if there is none.
	 */
	private String parentOf(final String placeId, final Integer year){
		final List<PlaceLink> links = placeParents.get(placeId);
		if(links == null)
			return null;
		if(links.size() == 1)
			return links.getFirst().parent();

		if(year != null)
			for(final PlaceLink link : links)
				if(link.contains(year))
					return link.parent();

		//no era fits: the one that has no limit, else the first one
		lost.merge("place_eras", 1, Integer::sum);
		for(final PlaceLink link : links)
			if(link.from() == null && link.to() == null)
				return link.parent();
		return links.getFirst().parent();
	}

	private void writePlace(final int level, final FLEFRecord citation, final ExportDate.Value when) throws IOException{
		final String placeId = FLEFRecordHelper.getChildValue(citation, "place");
		final FLEFRecord place = model.getRecordById(placeId);
		if(place == null && StringUtils.isBlank(FLEFRecordHelper.getChildValue(citation, "original_text")))
			return;

		final Integer year = yearOf(when);
		final String text = (place != null? placeText(placeId, year): FLEFRecordHelper.getChildValue(citation, "original_text"));
		if(StringUtils.isBlank(text))
			return;

		w.line(level, GedcomTags.PLAC, text);
		if(place == null)
			return;

		final String form = placeForm(placeId, year);
		if(form != null)
			w.line(level + 1, GedcomTags.FORM, form);

		final GeoCoordinate coordinates = GeoCoordinate.parse(PlaceReader.extractCoordinates(place));
		if(coordinates != null){
			w.line(level + 1, GedcomTags.MAP);
			w.verbatim(level + 2, GedcomTags.LATI, (coordinates.latitude() >= 0? "N": "S") + String.format(Locale.ROOT, "%.6f", Math.abs(coordinates.latitude())));
			w.verbatim(level + 2, GedcomTags.LONG, (coordinates.longitude() >= 0? "E": "W") + String.format(Locale.ROOT, "%.6f", Math.abs(coordinates.longitude())));
		}
		writeNotes(level + 1, place);
	}

	/** The names of the levels of a place ({@code City, County, Country}: its type and the ones of the places that contain it), null if none is known. */
	private String placeForm(final String placeId, final Integer year){
		final List<String> levels = new ArrayList<>();
		final Set<String> visited = new HashSet<>();
		boolean known = false;
		String id = placeId;
		while(id != null && visited.add(id)){
			final FLEFRecord place = model.getRecordById(id);
			if(place == null)
				break;

			if(StringUtils.isNotBlank(PlaceReader.extractPrimaryName(place))){
				final String type = StringUtils.trimToNull(PlaceReader.extractType(place));
				known |= (type != null);
				levels.add(type != null? StringUtils.capitalize(Strings.CS.replace(type, "_", " ")): "");
			}
			id = parentOf(id, year);
		}
		return (known? String.join(", ", levels): null);
	}

	/** The name of a place with the ones of the places that contain it: {@code Borgo, Treviso, Veneto}. */
	private String placeText(final String placeId, final Integer year){
		final StringBuilder sb = new StringBuilder();
		final Set<String> visited = new HashSet<>();
		String id = placeId;
		while(id != null && visited.add(id)){
			final FLEFRecord place = model.getRecordById(id);
			if(place == null)
				break;

			placesWritten.add(id);
			final String name = PlaceReader.extractPrimaryName(place);
			if(StringUtils.isNotBlank(name)){
				if(!sb.isEmpty())
					sb.append(", ");
				sb.append(name);
			}
			id = parentOf(id, year);
		}
		return sb.toString();
	}

	/* ======================================================================
	 *                          Families
	 * ====================================================================== */

	private void writeFamily(final ExportView.Family family, final String xref) throws IOException{
		w.record(xref, GedcomTags.FAM);
		final FLEFRecord group = family.group();
		if(group != null)
			writeRestriction(1, group);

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
		if(husband != null && individualX.containsKey(husband))
			w.pointer(1, GedcomTags.HUSB, individualX.get(husband));
		if(wife != null && individualX.containsKey(wife))
			w.pointer(1, GedcomTags.WIFE, individualX.get(wife));
		for(final ExportView.ChildLink child : family.children())
			if(individualX.containsKey(child.childId()))
				w.pointer(1, GedcomTags.CHIL, individualX.get(child.childId()));

		unionKind = unionKindOf(family.union());
		if(unionKind != null)
			w.verbatim(1, GedcomTags.CUSTOM_UNION_KIND, unionKind);
		boolean hasMarriage = false;
		for(final ExportView.EventUse use : family.events()){
			writeEvent(1, use, true);
			hasMarriage |= EventReader.ENUM_TYPE_MARRIAGE.equals(use.type());
		}
		if(!hasMarriage && family.union() != null)
			writeUnion(family.union());
		if(group != null)
			for(final FLEFRecord attribute : groupAttributesOf(group.getId()))
				writeGroupAttribute(attribute);

		if(group != null){
			writeCitations(1, citationsOf(group));
			writeNotes(1, group);
			writeMediaLinks(1, group);
			//(the name that the importer gives to a family, "A and B family", is not a note)
			final String name = StringUtils.trimToNull(GroupReader.displayName(group));
			if(name != null && !FamilyNames.isGenerated(name))
				w.line(1, GedcomTags.NOTE, name);
			writeChange(1, group);
		}
	}

	/** @return	{@code civil} or {@code religious} if the relationship between the spouses says so (it is the TYPE of their marriage), else null. */
	private static String unionKindOf(final FLEFRecord union){
		final String type = (union != null? RelationshipReader.extractType(union): null);
		if(RelationshipReader.ENUM_TYPE_CIVIL_SPOUSE.equals(type))
			return GedcomTags.MARRIAGE_CIVIL;
		return (RelationshipReader.ENUM_TYPE_RELIGIOUS_SPOUSE.equals(type)? GedcomTags.MARRIAGE_RELIGIOUS: null);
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

	/** A residence, the number of children or another fact of a family: {@code RESI}, {@code NCHI}, {@code EVEN} (5.5.1) or {@code FACT} (7.0). */
	private void writeGroupAttribute(final FLEFRecord attribute) throws IOException{
		final String type = StringUtils.defaultString(FLEFRecordHelper.getChildValue(attribute, GroupAttributeReader.TAG_TYPE))
			.toLowerCase(Locale.ROOT);
		final String value = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(attribute, GroupAttributeReader.TAG_VALUE));
		switch(type){
			case GroupAttributeReader.ENUM_TYPE_RESIDENCE -> {
				if(value != null)
					w.line(1, GedcomTags.RESI, value);
				else
					w.verbatim(1, GedcomTags.RESI, "Y");
			}
			case GroupAttributeReader.ENUM_TYPE_CHILDREN_COUNT -> w.line(1, GedcomTags.NCHI, value);
			default -> {
				w.line(1, (version7? GedcomTags.FACT: GedcomTags.EVEN), value);
				w.line(2, GedcomTags.TYPE, Strings.CS.replace(type, "_", " "));
			}
		}
		final ExportDate.Value from = ExportDate.read(FLEFRecordHelper.findChild(attribute, GroupAttributeReader.TAG_VALID_FROM));
		final ExportDate.Value to = ExportDate.read(FLEFRecordHelper.findChild(attribute, GroupAttributeReader.TAG_VALID_TO));
		writeDate(2, validity(from, to));
		final FLEFRecord place = FLEFRecordHelper.findChild(attribute, GroupAttributeReader.TAG_PLACE);
		if(place != null)
			writePlace(2, place, from);
		writeRestriction(2, attribute);
		writeCitations(2, citationsOf(attribute));
		writeNotes(2, attribute);
		writeMediaLinks(2, attribute);
	}

	/** The union that has no marriage event: a marriage, an engagement or a partnership, dated by the validity of the relationship. */
	private void writeUnion(final FLEFRecord relationship) throws IOException{
		final String type = RelationshipReader.extractType(relationship);
		final boolean engagement = RelationshipReader.ENUM_TYPE_ENGAGED_PARTNER.equals(type);
		final boolean partnership = RelationshipReader.ENUM_TYPE_COHABITING_PARTNER.equals(type);
		final ExportDate.Value from = ExportDate.read(FLEFRecordHelper.findChild(relationship, RelationshipReader.TAG_VALID_FROM));
		final GedcomDates.Text date = GedcomDates.format(from, version7);
		final List<FLEFRecord> citations = citationsOf(relationship);
		final boolean details = (date != null || partnership || !citations.isEmpty() || FLEFRecordHelper.findChild(relationship, "note") != null);
		final String tag = (engagement? GedcomTags.ENGA: (partnership? GedcomTags.EVEN: GedcomTags.MARR));
		if(details)
			w.line(1, tag);
		else
			w.verbatim(1, tag, "Y");
		if(partnership)
			w.line(2, GedcomTags.TYPE, "cohabitation");
		writeDate(2, date);
		writeCitations(2, citations);
		writeNotes(2, relationship);
	}

	private SexType sexOf(final String individualId){
		final FLEFRecord individual = model.getRecordById(individualId);
		return (individual != null? PreferredSex.of(individual, model): SexType.UNKNOWN);
	}

	/* ======================================================================
	 *                          Sources, repositories, media
	 * ====================================================================== */

	private void writeSource(final FLEFRecord source) throws IOException{
		w.record(sourceX.get(source.getId()), GedcomTags.SOUR);
		final List<String> titles = SourceReader.extractTitles(source);
		w.line(1, GedcomTags.TITL, (titles.isEmpty()? source.getId(): titles.getFirst()));

		final List<String> authors = new ArrayList<>();
		for(final FLEFRecord author : FLEFRecordHelper.findChildren(source, SourceReader.TAG_AUTHOR))
			authors.add(agentText(author));
		authors.removeIf(StringUtils::isBlank);
		if(!authors.isEmpty())
			w.line(1, GedcomTags.AUTH, String.join(", ", authors));
		final String publisher = StringUtils.trimToNull(SourceReader.extractPublisher(source));
		if(publisher != null)
			w.line(1, GedcomTags.PUBL, publisher);

		for(final FLEFRecord citation : FLEFRecordHelper.findChildren(source, SourceReader.TAG_REPOSITORY))
			writeRepositoryCitation(citation, source);
		for(final FLEFRecord identifier : FLEFRecordHelper.findChildren(source, SourceReader.TAG_IDENTIFIER)){
			final String value = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(identifier, "value"));
			if(value != null){
				w.line(1, GedcomTags.REFN, value);
				w.line(2, GedcomTags.TYPE, Strings.CS.replace(StringUtils.defaultString(FLEFRecordHelper.getChildValue(identifier, "scheme")), "_", " "));
			}
		}

		//what GEDCOM has no place for goes in a note
		final List<String> extra = new ArrayList<>();
		for(int i = 1; i < titles.size(); i ++)
			extra.add(I18N.tf("export.source_note.alternative_title", titles.get(i)));
		final GedcomDates.Text date = GedcomDates.format(ExportDate.read(FLEFRecordHelper.findChild(source, SourceReader.TAG_DATE)), version7);
		//(the date of a cited source is written by the citations, as the date the entry was recorded)
		if(date != null && !citedSources().contains(source.getId()))
			extra.add(I18N.tf("export.source_note.date",
				StringUtils.defaultIfBlank(Strings.CS.removeEnd(Strings.CS.removeStart(date.text(), "("), ")"), date.note())));
		final FLEFRecord place = FLEFRecordHelper.findChild(source, SourceReader.TAG_PLACE);
		if(place != null){
			final String placeId = FLEFRecordHelper.getChildValue(place, "place");
			if(model.getRecordById(placeId) != null)
				extra.add(I18N.tf("export.source_note.place", placeText(placeId, null)));
		}
		final String kind = StringUtils.trimToNull(SourceReader.extractKind(source));
		if(kind != null)
			w.line(1, GedcomTags.CUSTOM_TYPE, Strings.CS.replace(kind, "_", " "));
		for(final String derived : SourceReader.extractDerivedFromIds(source)){
			final FLEFRecord from = model.getRecordById(derived);
			if(from != null)
				extra.add(I18N.tf("export.source_note.derived_from", SourceReader.extractPrimaryTitle(from)));
		}
		if(!extra.isEmpty())
			w.line(1, GedcomTags.NOTE, String.join("\n", extra));
		if(options.sources() == SourceLevel.FULL){
			//the texts that no citation references are the text of the source itself
			for(final FLEFRecord extract : extractsBySource().getOrDefault(source.getId(), List.of())){
				final String text = StringUtils.trimToNull(ExtractReader.extractText(extract));
				if(text != null && !citedExtracts().contains(extract.getId()))
					w.line(1, GedcomTags.TEXT, text);
			}
		}
		writeNotes(1, source);
		for(final FLEFRecord media : FLEFRecordHelper.findChildren(source, SourceReader.TAG_MEDIA))
			if(options.includeMedia() && mediaX.containsKey(media.getValue()))
				w.pointer(1, GedcomTags.OBJE, mediaX.get(media.getValue()));
		writeChange(1, source);
	}

	/** @return	The extracts by the id of their source (built once: the sources are written one after the other). */
	private Map<String, List<FLEFRecord>> extractsBySource(){
		if(extractsBySource == null)
			extractsBySource = ExtractReader.extractsBySource(model);
		return extractsBySource;
	}

	/** @return	The ids of the extracts that a citation references. */
	private Set<String> citedExtracts(){
		if(citedExtracts == null){
			citedExtracts = new HashSet<>();
			for(final FLEFRecord record : model.getRecords())
				collectCitedExtracts(record);
		}
		return citedExtracts;
	}

	/** @return	The ids of the sources that a citation references. */
	private Set<String> citedSources(){
		citedExtracts();
		return citedSources;
	}

	private void collectCitedExtracts(final FLEFRecord record){
		for(final FLEFRecord child : record.getChildren()){
			if(SourceCitationReader.TAG_EXTRACT.equals(child.getTag()) && child.getValue() != null)
				citedExtracts.add(child.getValue());
			else{
				if(SourceCitationReader.TAG_SOURCE.equals(child.getTag()) && child.getValue() == null){
					final String source = SourceCitationReader.extractSource(child);
					if(source != null)
						citedSources.add(source);
				}
				collectCitedExtracts(child);
			}
		}
	}

	private void writeRepositoryCitation(final FLEFRecord citation, final FLEFRecord source) throws IOException{
		final String id = FLEFRecordHelper.getChildValue(citation, "repository");
		final String xref = repositoryX.get(id);
		if(xref == null)
			return;

		w.pointer(1, GedcomTags.REPO, xref);
		String call = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(citation, "locator"));
		if(call == null)
			for(final FLEFRecord identifier : FLEFRecordHelper.findChildren(citation, "identifier"))
				if(call == null)
					call = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(identifier, "value"));
		if(call != null){
			w.line(2, GedcomTags.CALN, call);
			final String mediaType = StringUtils.trimToNull(SourceReader.extractMediaType(source));
			if(mediaType != null)
				w.line(3, GedcomTags.MEDI, mediaType);
		}
		for(final FLEFRecord remark : FLEFRecordHelper.findChildren(citation, "remark"))
			if(StringUtils.isNotBlank(remark.getValue()))
				w.line(2, GedcomTags.NOTE, remark.getValue());
	}

	private void writeRepository(final FLEFRecord repository) throws IOException{
		w.record(repositoryX.get(repository.getId()), GedcomTags.REPO);
		final List<String> names = RepositoryReader.extractNames(repository);
		w.line(1, GedcomTags.NAME, (names.isEmpty()? repository.getId(): names.getFirst()));
		writeContacts(1, FLEFRecordHelper.findChildren(repository, RepositoryReader.TAG_CONTACT));
		final FLEFRecord place = FLEFRecordHelper.findChild(repository, RepositoryReader.TAG_PLACE);
		if(place != null)
			writePlace(1, place, null);
		writeNotes(1, repository);
		writeChange(1, repository);
	}

	private void writeMedia(final FLEFRecord media) throws IOException{
		w.record(mediaX.get(media.getId()), GedcomTags.OBJE);
		final String uri = StringUtils.defaultString(MediaReader.extractUri(media));
		w.line(1, GedcomTags.FILE, fileReference(uri, version7));
		final String extension = StringUtils.lowerCase(StringUtils.substringAfterLast(StringUtils.substringBefore(uri, "?"), "."));
		//the format and the media type are the ones the file stated (kept as notes of the media), else the ones that the file name tells
		final String format = noteText(media, titlesOf("import.gedcom.title.format"));
		final String mediaType = noteText(media, titlesOf("import.gedcom.title.media_type"));
		if(version7)
			w.line(2, GedcomTags.FORM, mimeOf(extension, MediaReader.extractKind(media)));
		else{
			w.line(2, GedcomTags.FORM, StringUtils.defaultIfBlank(format, StringUtils.defaultIfBlank(extension, "unknown")));
			if(mediaType != null)
				w.line(3, GedcomTags.MEDI, mediaType);
		}
		final String description = StringUtils.trimToNull(MediaReader.extractDescription(media));
		if(description != null)
			w.line(2, GedcomTags.TITL, description);
		final GedcomDates.Text date = GedcomDates.format(ExportDate.read(FLEFRecordHelper.findChild(media, MediaReader.TAG_DATE)), version7);
		if(date != null && date.text() != null)
			w.verbatim(1, GedcomTags.CUSTOM_DATE, date.text());
		//(a date that GEDCOM cannot say is not written at all in GEDCOM 7.0, and is a phrase in parentheses in GEDCOM 5.5.1)
		if(date != null && (date.text() == null || date.text().startsWith("(")))
			lost.merge("phrases", 1, Integer::sum);
		final Set<String> publishedBy = titlesOf("import.gedcom.title.published_by");
		for(final FLEFRecord note : FLEFRecordHelper.findChildren(media, NoteReader.TAG_NOTE))
			if(publishedBy.contains(FLEFRecordHelper.getChildValue(note, NoteReader.TAG_TITLE))
					&& StringUtils.isNotBlank(NoteReader.extractText(note)))
				w.line(1, GedcomTags.CUSTOM_PUBLISHER, NoteReader.extractText(note));
		//the format and the media type are written as such
		final Set<String> skipped = new HashSet<>(titlesOf("import.gedcom.title.format"));
		skipped.addAll(titlesOf("import.gedcom.title.media_type"));
		skipped.addAll(publishedBy);
		writeNotes(1, media, skipped);
		writeChange(1, media);
	}

	/**
	 * @return	The title of the note that the importer makes in every language (the file may have been imported with an interface
	 * 	language other than the current one).
	 */
	private static Set<String> titlesOf(final String key){
		return TITLES.computeIfAbsent(key, k -> {
			final Set<String> titles = new HashSet<>();
			titles.add(I18N.t(k));
			for(final String language : Locale.getISOLanguages()){
				final String title = I18N.t(Locale.of(language), k, null);
				if(title != null)
					titles.add(title);
			}
			return titles;
		});
	}

	/** @return	The reference to a file as the format wants it: a path is written as it is in GEDCOM 5.5.1, as a URI reference in GEDCOM 7.0. */
	static String fileReference(final String path, final boolean version7){
		if(!version7 || path.isEmpty())
			return path;

		final String slashed = StringUtils.replaceChars(path, '\\', '/');
		try{
			if(slashed.length() > 2 && Character.isLetter(slashed.charAt(0)) && slashed.charAt(1) == ':' && slashed.charAt(2) == '/')
				return "file://" + new URI(null, null, "/" + slashed, null).toASCIIString();
			return new URI(slashed).toString();
		}
		catch(final URISyntaxException ignored){
			try{
				return new URI(null, null, slashed, null).toASCIIString();
			}
			catch(final URISyntaxException ignoredAgain){
				return slashed;
			}
		}
	}

	private static String noteText(final FLEFRecord record, final Set<String> titles){
		for(final FLEFRecord note : FLEFRecordHelper.findChildren(record, NoteReader.TAG_NOTE))
			if(titles.contains(FLEFRecordHelper.getChildValue(note, NoteReader.TAG_TITLE)))
				return StringUtils.trimToNull(NoteReader.extractText(note));
		return null;
	}

	private static String mimeOf(final String extension, final String kind){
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

	/** The text of an agent (the author of a source): the name of an individual or group, or the text. */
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

	/* ======================================================================
	 *                          Citations, notes, media links, change
	 * ====================================================================== */

	/** The citations of a record, with the ones of its date and place (they say where the whole fact comes from). */
	private List<FLEFRecord> citationsOf(final FLEFRecord record){
		if(!withSources)
			return List.of();

		final List<FLEFRecord> citations = new ArrayList<>();
		citations.addAll(FLEFRecordHelper.findChildren(record, "source"));
		citations.addAll(FLEFRecordHelper.findChildren(record, "date.source"));
		citations.addAll(FLEFRecordHelper.findChildren(record, "place.source"));
		citations.addAll(FLEFRecordHelper.findChildren(record, "cause.source"));
		citations.addAll(FLEFRecordHelper.findChildren(record, "valid_from.source"));
		return citations;
	}

	private void writeCitations(final int level, final List<FLEFRecord> citations) throws IOException{
		writeCitations(level, citations, null);
	}

	/** @param citedTag	The tag of the event the citations are attached to: a source that states it ({@code direct} evidence) cites that event ({@code EVEN}). */
	private void writeCitations(final int level, final List<FLEFRecord> citations, final String citedTag) throws IOException{
		writeCitations(level, citations, citedTag, null);
	}

	/** @param role	The role of the individual in the cited event, if it is not the principal one. */
	private void writeCitations(final int level, final List<FLEFRecord> citations, final String citedTag, final String role)
			throws IOException{
		//the citations of the same source and page are one entry (GEDCOM has one for it): the information of all of them is merged into it
		final Map<String, List<FLEFRecord>> groups = new LinkedHashMap<>();
		for(final FLEFRecord citation : citations){
			final String source = SourceCitationReader.extractSource(citation);
			final String xref = (source != null? sourceX.get(source): null);
			if(xref == null)
				continue;

			if(SourceCitationReader.isContradicting(citation)){
				lost.merge("contradicting", 1, Integer::sum);
				continue;
			}
			final String locator = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(citation, SourceCitationReader.TAG_LOCATOR));
			groups.computeIfAbsent(xref + "|" + locator, key -> new ArrayList<>())
				.add(citation);
		}

		for(final List<FLEFRecord> group : groups.values()){
			final FLEFRecord first = group.get(0);
			final String source = SourceCitationReader.extractSource(first);
			final String xref = sourceX.get(source);
			final String locator = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(first, SourceCitationReader.TAG_LOCATOR));

			w.pointer(level, GedcomTags.SOUR, xref);
			if(locator != null)
				w.line(level + 1, GedcomTags.PAGE, locator);

			//the date the entry was recorded in the source is the date of the source (the importer moves it there)
			final GedcomDates.Text entryDate = GedcomDates.format(ExportDate.read(FLEFRecordHelper.findChild(model.getRecordById(source),
				SourceReader.TAG_DATE)), version7);
			final Set<String> texts = new LinkedHashSet<>();
			final Set<FLEFRecord> extracts = new LinkedHashSet<>();
			String quality = null;
			String cited = null;
			for(final FLEFRecord citation : group){
				if(options.sources() == SourceLevel.FULL)
					for(final FLEFRecord extract : ExtractReader.extractsOf(citation, model)){
						extracts.add(extract);
						final String text = StringUtils.trimToNull(ExtractReader.extractText(extract));
						if(text != null)
							texts.add(text);
					}
				if(citedTag != null && options.sources() == SourceLevel.FULL){
					final String citedEvent = citedEventOf(citation, citedTag, role);
					if(cited == null)
						cited = citedEvent;
					else if(citedEvent != null && !cited.equals(citedEvent))
						//a citation has one cited event: this is the only information that cannot be merged
						lost.merge("citations", 1, Integer::sum);
				}
				//the best assessment of the merged citations
				final String assessed = qualityOf(citation);
				if(assessed != null && (quality == null || assessed.compareTo(quality) > 0))
					quality = assessed;
			}
			final boolean hasEntryDate = (entryDate != null && entryDate.text() != null && !entryDate.text().startsWith("("));
			if(entryDate != null && !hasEntryDate && entryDatesLost.add(source))
				lost.merge("phrases", 1, Integer::sum);
			if(hasEntryDate || !texts.isEmpty()){
				w.line(level + 1, GedcomTags.DATA);
				if(hasEntryDate)
					w.verbatim(level + 2, GedcomTags.DATE, entryDate.text());
				for(final String text : texts)
					w.line(level + 2, GedcomTags.TEXT, text);
			}
			if(cited != null){
				w.verbatim(level + 1, GedcomTags.EVEN, cited);
				if(role != null)
					writeCitedRole(level + 2, role);
			}
			if(options.includeMedia() && options.sources() == SourceLevel.FULL){
				final Set<String> mediaWritten = new HashSet<>();
				for(final FLEFRecord extract : extracts){
					final FLEFRecord part = FLEFRecordHelper.findChild(extract, ExtractReader.TAG_MEDIA_PART);
					final String mediaXref = (part != null? mediaX.get(FLEFRecordHelper.getChildValue(part, ExtractReader.TAG_MEDIA)): null);
					if(mediaXref != null){
						final FLEFRecord crop = FLEFRecordHelper.findChild(part, ExtractReader.TAG_CROP);
						//the same media (and crop) of two merged citations is written once
						if(!mediaWritten.add(mediaXref + "|" + crop))
							continue;

						w.pointer(level + 1, GedcomTags.OBJE, mediaXref);
						writeCrop(level + 2, crop);
					}
				}
			}
			if(quality != null)
				w.verbatim(level + 1, GedcomTags.QUAY, quality);
		}
	}

	/** @return	The event that the citation says it is about ({@code null} if it says nothing about it). */
	private static String citedEventOf(final FLEFRecord citation, final String citedTag, final String role){
		final FLEFRecord evidence = FLEFRecordHelper.findChild(citation, SourceCitationReader.TAG_EVIDENCE);
		final String evidenceType = (evidence != null
			? FLEFRecordHelper.getChildValue(evidence, EvidenceQualifiersReader.TAG_EVIDENCE_TYPE): null);
		String cited = null;
		if(EvidenceQualifiersReader.ENUM_EVIDENCE_TYPE_DIRECT.equals(evidenceType))
			cited = citedTag;
		else if(EvidenceQualifiersReader.ENUM_EVIDENCE_TYPE_INDIRECT.equals(evidenceType))
			//the source is about another event (which FLEF does not say): the one that is not this one
			cited = (citedTag.equals(GedcomTags.EVEN)? GedcomTags.OTHER: GedcomTags.EVEN);
		if(cited == null && role != null)
			cited = citedTag;
		return cited;
	}

	/** @return	What a citation says is the cited event: its tag, or its type when it has no tag of its own (the importer reads it back). */
	private static String citedTagOf(final String tag, final String type){
		if(tag != null)
			return tag;

		return (StringUtils.isBlank(type) || GENERIC_TYPES.contains(type)? GedcomTags.EVEN: type.toUpperCase(Locale.ROOT));
	}

	/** The role of the individual in the cited event, as the importer reads it ({@code SOUR.EVEN.ROLE}). */
	private void writeCitedRole(final int level, final String role) throws IOException{
		final String name = Strings.CS.replace(role.toLowerCase(Locale.ROOT), "_", " ");
		switch(role.toLowerCase(Locale.ROOT)){
			case EventParticipationReader.ENUM_ROLE_WITNESS -> w.verbatim(level, GedcomTags.ROLE, GedcomTags.WITN);
			case EventParticipationReader.ENUM_ROLE_OFFICIANT -> w.verbatim(level, GedcomTags.ROLE, GedcomTags.OFFICIATOR);
			default -> {
				if(version7){
					w.verbatim(level, GedcomTags.ROLE, GedcomTags.OTHER);
					w.line(level + 1, GedcomTags.PHRASE, name);
				}
				else
					w.line(level, GedcomTags.ROLE, name.toUpperCase(Locale.ROOT));
			}
		}
	}

	/**
	 * The certainty assessment of a citation (the inverse of what the importer makes of a QUAY): primary information is 3, secondary
	 * is 2, anything else that was assessed is 1.
	 */
	private static String qualityOf(final FLEFRecord citation){
		final FLEFRecord evidence = FLEFRecordHelper.findChild(citation, SourceCitationReader.TAG_EVIDENCE);
		if(evidence == null)
			return null;

		final String information = FLEFRecordHelper.getChildValue(evidence, EvidenceQualifiersReader.TAG_INFORMATION_TYPE);
		if(EvidenceQualifiersReader.INFORMATION_TYPE_PRIMARY.equals(information))
			return GedcomTags.QUALITY_PRIMARY;
		return (EvidenceQualifiersReader.INFORMATION_TYPE_SECONDARY.equals(information)? GedcomTags.QUALITY_SECONDARY: GedcomTags.QUALITY_OTHER);
	}

	private void writeNotes(final int level, final FLEFRecord record) throws IOException{
		writeNotes(level, record, Set.of());
	}

	/** @param skippedTitles	The titles of the notes that are not written (they are written in another way). */
	private void writeNotes(final int level, final FLEFRecord record, final Set<String> skippedTitles) throws IOException{
		for(final FLEFRecord note : FLEFRecordHelper.findChildren(record, NoteReader.TAG_NOTE)){
			//only the end is trimmed (and the leading blank lines): the indentation of Markdown (lists, code) is kept
			final String text = StringUtils.stripStart(StringUtils.stripEnd(RECORD_LINK.matcher(StringUtils.defaultString(NoteReader.extractText(note)))
				.replaceAll("$1"), null), "\r\n");
			if(StringUtils.isBlank(text))
				continue;

			final String title = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(note, NoteReader.TAG_TITLE));
			if(title != null && skippedTitles.contains(title))
				continue;

			w.line(level, GedcomTags.NOTE, (title != null? title + "\n\n": "") + text);
			if(version7 && NoteReader.MIME_MARKDOWN.equals(NoteReader.normalizeMime(FLEFRecordHelper.getChildValue(note, NoteReader.TAG_MIME))))
				w.verbatim(level + 1, GedcomTags.MIME, NoteReader.MIME_MARKDOWN);
			//the sources of a note are the ones of the note itself
			if(withSources)
				writeCitations(level + 1, FLEFRecordHelper.findChildren(note, "source"));
		}
	}

	private void writeMediaLinks(final int level, final FLEFRecord record) throws IOException{
		if(!options.includeMedia())
			return;

		final FLEFRecord preferred = FLEFRecordHelper.findChild(record, IndividualReader.TAG_PREFERRED_IMAGE);
		final String preferredId = (preferred != null? FLEFRecordHelper.getChildValue(preferred, "media"): null);
		boolean preferredWritten = false;
		for(final FLEFRecord citation : FLEFRecordHelper.findChildren(record, "media")){
			final String mediaId = FLEFRecordHelper.getChildValue(citation, "media");
			final String xref = mediaX.get(mediaId);
			if(xref == null)
				continue;

			w.pointer(level, GedcomTags.OBJE, xref);
			final boolean isPreferred = (!preferredWritten && mediaId.equals(preferredId));
			preferredWritten |= isPreferred;
			if(isPreferred)
				w.verbatim(level + 1, GedcomTags.CUSTOM_PREFERRED, "Y");
			writeCrop(level + 1, FLEFRecordHelper.findChild(citation, "crop"));
			final String caption = StringUtils.trimToNull(FLEFRecordHelper.getChildValue(citation, "caption"));
			if(version7 && caption != null)
				w.line(level + 1, GedcomTags.TITL, caption);
			else if(caption != null)
				lost.merge("media_details", 1, Integer::sum);
		}
	}

	/** Writes the crop of a media link: {@code CROP} in GEDCOM 7.0, the custom {@code _CUT} and {@code _CUTD} in 5.5.1. */
	private void writeCrop(final int level, final FLEFRecord crop) throws IOException{
		if(crop == null)
			return;

		final String x = FLEFRecordHelper.getChildValue(crop, CropReader.TAG_X);
		final String y = FLEFRecordHelper.getChildValue(crop, CropReader.TAG_Y);
		final String width = FLEFRecordHelper.getChildValue(crop, CropReader.TAG_WIDTH);
		final String height = FLEFRecordHelper.getChildValue(crop, CropReader.TAG_HEIGHT);
		if(x == null || y == null || width == null || height == null)
			return;

		if(version7){
			w.line(level, GedcomTags.CROP);
			w.verbatim(level + 1, GedcomTags.TOP, y);
			w.verbatim(level + 1, GedcomTags.LEFT, x);
			w.verbatim(level + 1, GedcomTags.HEIGHT, height);
			w.verbatim(level + 1, GedcomTags.WIDTH, width);
		}
		else{
			w.verbatim(level, GedcomTags.CUSTOM_CUT_FLAG, "Y");
			w.verbatim(level, GedcomTags.CUSTOM_CUT, x + " " + y + " " + width + " " + height);
		}
	}

	private void writeRestriction(final int level, final FLEFRecord record) throws IOException{
		final String privacy = StringUtils.defaultString(FLEFRecordHelper.getChildValue(record, PrivacyReader.TAG_PRIVACY + "." + PrivacyReader.TAG_LEVEL));
		if(PrivacyReader.isConfidential(privacy))
			w.verbatim(level, GedcomTags.RESN, GedcomTags.CONFIDENTIAL);
		else if(PrivacyReader.isRestricted(privacy))
			w.verbatim(level, GedcomTags.RESN, "PRIVACY");
	}

	private void writeChange(final int level, final FLEFRecord record) throws IOException{
		final String created = FLEFRecordHelper.getChildValue(record, "audit.creation.date");
		final List<FLEFRecord> updates = FLEFRecordHelper.findChildren(record, "audit.update");
		String changed = null;
		for(final FLEFRecord update : updates){
			final String date = FLEFRecordHelper.getChildValue(update, "date");
			if(date != null)
				changed = date;
		}
		if(version7 && GedcomDates.administrativeDate(created) != null){
			w.line(level, GedcomTags.CREA);
			w.verbatim(level + 1, GedcomTags.DATE, GedcomDates.administrativeDate(created));
			w.verbatim(level + 2, GedcomTags.TIME, GedcomDates.administrativeTime(created));
		}
		final String last = (changed != null? changed: (version7? null: created));
		if(last != null && GedcomDates.administrativeDate(last) != null){
			w.line(level, GedcomTags.CHAN);
			w.verbatim(level + 1, GedcomTags.DATE, GedcomDates.administrativeDate(last));
			w.verbatim(level + 2, GedcomTags.TIME, GedcomDates.administrativeTime(last));
		}
	}

}
