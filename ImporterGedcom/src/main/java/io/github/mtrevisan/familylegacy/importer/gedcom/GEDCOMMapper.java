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
package io.github.mtrevisan.familylegacy.importer.gedcom;

import io.github.mtrevisan.familylegacy.io.model.readers.ConfidenceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.MediaReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NameReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PrivacyReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.TextValueVariantReader;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;


/**
 * Mappa i tag e valori GEDCOM 5.5.1 e 7 ai valori enum di FLEF 0.2.0.
 * Tutti i confronti sono case‑insensibili.
 */
public final class GEDCOMMapper{

	/** Type of the generic event (EVEN) and fact (FACT) tags, whose actual type is given by their TYPE. */
	public static final String TAG_GENERIC_EVENT = "EVEN";
	public static final String TAG_GENERIC_FACT = "FACT";
	public static final String TAG_NOTE = "NOTE";
	public static final String TAG_SOURCE = "SOUR";
	public static final String TAG_DATE = "DATE";
	public static final String TAG_CENSUS = "CENS";
	/** The events that prove that an individual has died by their date: the death, the burial, the cremation. */
	public static final List<String> DEATH_PROOF_TAGS = List.of("DEAT", "BURI", "CREM");
	public static final String TAG_TYPE = "TYPE";
	public static final String TAG_MULTIMEDIA = "OBJE";
	public static final String TAG_PLACE = "PLAC";
	public static final String TAG_LANGUAGE = "LANG";
	public static final String TAG_WIFE = "WIFE";
	public static final String TAG_HUSBAND = "HUSB";
	public static final String TAG_ROLE = "ROLE";
	public static final String TAG_REPOSITORY = "REPO";
	public static final String TAG_INDIVIDUAL = "INDI";
	public static final String TAG_ADOPTION = "ADOP";
	public static final String TAG_VERSION = "VERS";
	public static final String TAG_TRANSLATION = "TRAN";
	public static final String TAG_TITLE = "TITL";
	public static final String TAG_NAME = "NAME";
	public static final String TAG_FAMILY_CHILD = "FAMC";
	public static final String TAG_ASSOCIATION = "ASSO";
	public static final String TAG_AGE = "AGE";
	public static final String TAG_ADDRESS = "ADDR";
	public static final String TAG_HEADER = "HEAD";
	public static final String TAG_FAMILY = "FAM";
	public static final String TAG_FORM = "FORM";
	public static final String TAG_DESCRIPTION = "DESC";
	public static final String TAG_SEALING_CHILD = "SLGC";
	/** Custom tag: a task to do. */
	public static final String TAG_TODO = "_TODO";
	/** Custom tag: the married name. */
	public static final String TAG_MARRIED_NAME = "_MARNM";
	/** Custom tag: an alias ("also known as"). */
	public static final String TAG_AKA = "_AKA";
	/** The prefix of the links to the records of the file in the notes. */
	public static final String FLEF_LINK_PREFIX = "flef:";
	/** The media type of a note with links. */
	public static final String MIME_MARKDOWN = "text/markdown";

	public static final String TAG_REFERENCE_NUMBER = "REFN";
	public static final String TAG_UID = "UID";
	public static final String TAG_CUSTOM_UID = "_UID";
	public static final String TAG_EXTERNAL_ID = "EXID";
	public static final String TAG_RECORD_FILE_NUMBER = "RFN";
	public static final String TAG_ANCESTRAL_FILE_NUMBER = "AFN";
	public static final String TAG_FAMILY_SEARCH_ID = "_FSFTID";
	public static final String TAG_POSTAL_CODE = "POST";
	public static final String TAG_PHONE = "PHON";
	public static final String TAG_EMAIL = "EMAIL";
	public static final String TAG_FAX = "FAX";
	public static final String TAG_WEB = "WWW";
	public static final String TAG_CUSTOM_EMAIL = "_EMAIL";
	public static final String TAG_CUSTOM_WEB = "_WWW";
	public static final String TAG_MAP = "MAP";
	public static final String TAG_CROP = "CROP";
	public static final String TAG_BLOB = "BLOB";
	public static final String TAG_STATUS = "STAT";
	public static final String TAG_SEX = "SEX";
	public static final String TAG_DATA = "DATA";
	public static final String TAG_BIRTH = "BIRT";
	public static final String TAG_CHANGE = "CHAN";
	public static final String TAG_CREATION = "CREA";
	public static final String TAG_RESTRICTION = "RESN";
	public static final String TAG_SPOUSE_FAMILY = "FAMS";
	public static final String TAG_CHILD = "CHIL";
	public static final String TAG_NON_EVENT = "NO";
	public static final String TAG_ALIAS = "ALIA";
	public static final String TAG_SUBMITTER = "SUBM";
	public static final String TAG_ABBREVIATION = "ABBR";
	public static final String TAG_AUTHOR = "AUTH";
	public static final String TAG_PUBLICATION = "PUBL";
	public static final String TAG_TEXT = "TEXT";
	public static final String TAG_FILE = "FILE";
	public static final String TAG_NUMBER_OF_CHILDREN = "NCHI";
	public static final String TAG_CAUSE = "CAUS";
	public static final String TAG_AGENCY = "AGNC";
	public static final String TAG_RELIGION = "RELI";
	public static final String TAG_TEMPLE = "TEMP";
	public static final String TAG_CONCATENATION = "CONC";
	public static final String TAG_CONTINUATION = "CONT";
	public static final String TAG_CHARACTER_SET = "CHAR";
	public static final String TAG_GEDCOM = "GEDC";
	public static final String TAG_PHRASE = "PHRASE";
	public static final String TAG_CALL_NUMBER = "CALN";
	public static final String TAG_MIME = "MIME";
	public static final String TAG_CUSTOM_DATE = "_DATE";
	public static final String TAG_CUSTOM_PUBLISHER = "_PUBL";
	public static final String TAG_CUSTOM_PRIMARY = "_PRIMARY";
	public static final String TAG_CUSTOM_PREFERRED = "_PREF";
	/** The kind of the union of a family ({@code civil} or {@code religious}), written by the exporters. */
	public static final String TAG_CUSTOM_UNION_KIND = "_KIND";
	public static final String TAG_CUSTOM_CUT = "_CUTD";
	public static final String TAG_LATITUDE = "LATI";
	public static final String TAG_LONGITUDE = "LONG";
	public static final String TAG_PHONETIC = "FONE";
	public static final String TAG_ROMANIZED = "ROMN";
	public static final String TAG_NAME_PREFIX = "NPFX";
	public static final String TAG_GIVEN_NAME = "GIVN";
	public static final String TAG_NICKNAME = "NICK";
	public static final String TAG_SURNAME_PREFIX = "SPFX";
	public static final String TAG_SURNAME = "SURN";
	public static final String TAG_NAME_SUFFIX = "NSFX";
	public static final String TAG_MARRIAGE = "MARR";
	public static final String TAG_DEATH = "DEAT";
	public static final String TAG_RESIDENCE = "RESI";
	public static final String TAG_DIVORCE = "DIV";
	public static final String TAG_ANNULMENT = "ANUL";
	public static final String TAG_PEDIGREE = "PEDI";
	public static final String TAG_TIME = "TIME";
	public static final String TAG_PAGE = "PAGE";
	public static final String TAG_QUALITY = "QUAY";
	public static final String TAG_MEDIA_TYPE = "MEDI";
	public static final String TAG_LEFT = "LEFT";
	public static final String TAG_TOP = "TOP";
	public static final String TAG_WIDTH = "WIDTH";
	public static final String TAG_HEIGHT = "HEIGHT";
	public static final String TAG_RELATIONSHIP = "RELA";
	public static final String TAG_ADDRESS_LINE_1 = "ADR1";
	public static final String TAG_ADDRESS_LINE_2 = "ADR2";
	public static final String TAG_ADDRESS_LINE_3 = "ADR3";
	public static final String TAG_CITY = "CITY";
	public static final String TAG_STATE = "STAE";
	public static final String TAG_COUNTRY = "CTRY";
	public static final String TAG_COPYRIGHT = "COPR";
	public static final String TAG_SHARED_NOTE = "SNOTE";

	/** The identifiers that FLEF cannot store: reported as discarded. */
	public static final Set<String> IDENTIFIER_TAGS = Set.of(TAG_REFERENCE_NUMBER, TAG_UID, TAG_CUSTOM_UID, TAG_EXTERNAL_ID,
		TAG_RECORD_FILE_NUMBER, TAG_ANCESTRAL_FILE_NUMBER, TAG_FAMILY_SEARCH_ID);
	/**
	 * The technical tags (metadata about the file or about the program that wrote it, links redundant with other records): their
	 * loss is not reported.
	 */
	public static final Set<String> TECHNICAL_TAGS = Set.of("RIN", "SUBN", "SDATE", "ANCI", "DESI", TAG_SPOUSE_FAMILY, TAG_SUBMITTER,
		TAG_CHARACTER_SET, TAG_GEDCOM, "DEST", TAG_FILE, "SCHMA", "_CRE", "_UPD", TAG_CHANGE, TAG_CREATION, TAG_CONCATENATION, TAG_CONTINUATION);
	/** The contact tags of an address. */
	public static final Set<String> CONTACT_TAGS = Set.of(TAG_PHONE, TAG_EMAIL, TAG_FAX, TAG_WEB, TAG_CUSTOM_EMAIL, TAG_CUSTOM_WEB);

	/** The tags of an individual read by the converter (apart from the events and the attributes). */
	public static final Set<String> INDIVIDUAL_CONSUMED_TAGS = Set.of(TAG_NAME, TAG_SEX, TAG_SOURCE, TAG_NOTE, TAG_MULTIMEDIA,
		TAG_FAMILY_CHILD, TAG_ALIAS, TAG_ASSOCIATION, TAG_RESTRICTION);
	/** The tags of a family read by the converter (apart from the events and the attributes). */
	public static final Set<String> FAMILY_CONSUMED_TAGS = Set.of(TAG_HUSBAND, TAG_WIFE, TAG_CHILD, TAG_NUMBER_OF_CHILDREN, TAG_SOURCE,
		TAG_NOTE, TAG_NON_EVENT, TAG_ASSOCIATION, TAG_MULTIMEDIA, TAG_RESTRICTION, TAG_CUSTOM_UNION_KIND);
	/** The tags of an event or of an attribute read by the converter. */
	public static final Set<String> EVENT_CONSUMED_TAGS = Set.of(TAG_TYPE, TAG_DATE, TAG_PLACE, TAG_ADDRESS, TAG_CAUSE, TAG_AGENCY,
		TAG_RELIGION, TAG_TEMPLE, TAG_STATUS, TAG_FAMILY_CHILD, TAG_SOURCE, TAG_NOTE, TAG_MULTIMEDIA, TAG_RESTRICTION, TAG_AGE,
		TAG_HUSBAND, TAG_WIFE, TAG_ASSOCIATION, TAG_POSTAL_CODE, TAG_PHONE, TAG_EMAIL, TAG_FAX, TAG_WEB, TAG_CUSTOM_EMAIL, TAG_CUSTOM_WEB);
	/** The tag some programs use for the type of a source (census, church register...). */
	public static final String TAG_SOURCE_TYPE = "_TYPE";
	public static final Set<String> SOURCE_CONSUMED_TAGS = Set.of(TAG_TITLE, TAG_ABBREVIATION, TAG_AUTHOR, TAG_PUBLICATION, TAG_DATA,
		TAG_TEXT, TAG_REPOSITORY, TAG_MULTIMEDIA, TAG_NOTE, TAG_RESTRICTION);
	/** The tags of a repository read by the converter. */
	public static final Set<String> REPOSITORY_CONSUMED_TAGS = Set.of(TAG_NAME, TAG_PLACE, TAG_ADDRESS, TAG_PHONE, TAG_EMAIL, TAG_FAX,
		TAG_WEB, TAG_CUSTOM_EMAIL, TAG_CUSTOM_WEB, TAG_NOTE, TAG_RESTRICTION);
	/** The tags of a multimedia record read by the converter. */
	public static final Set<String> MULTIMEDIA_CONSUMED_TAGS = Set.of(TAG_FILE, TAG_FORM, TAG_TITLE, TAG_CUSTOM_DATE, TAG_CUSTOM_PUBLISHER,
		TAG_CUSTOM_PRIMARY, TAG_CUSTOM_PREFERRED, TAG_CUSTOM_CUT, TAG_CROP, TAG_NOTE, TAG_RESTRICTION, TAG_SOURCE, TAG_BLOB);
	/** The tags of a submitter read by the converter (or reported apart). */
	public static final Set<String> SUBMITTER_CONSUMED_TAGS = Set.of(TAG_NAME, TAG_ADDRESS, TAG_PHONE, TAG_EMAIL, TAG_FAX, TAG_WEB,
		TAG_CUSTOM_EMAIL, TAG_CUSTOM_WEB, TAG_LANGUAGE, TAG_RECORD_FILE_NUMBER, TAG_NOTE, TAG_MULTIMEDIA);
	/** The tags of a note record read by the converter. */
	public static final Set<String> NOTE_CONSUMED_TAGS = Set.of(TAG_SOURCE, TAG_MIME, TAG_LANGUAGE, TAG_TRANSLATION);
	/** The tags of a personal name read by the converter. */
	public static final Set<String> NAME_CONSUMED_TAGS = Set.of(TAG_TYPE, TAG_NAME_PREFIX, TAG_GIVEN_NAME, TAG_NICKNAME,
		TAG_SURNAME_PREFIX, TAG_SURNAME, TAG_NAME_SUFFIX, TAG_PHONETIC, TAG_ROMANIZED, TAG_TRANSLATION, TAG_SOURCE, TAG_NOTE);

	/** Custom tags (underscore tags) that never are an event, even with a date: they are about the record itself. */
	static final Set<String> CUSTOM_NON_EVENT_TAGS = Set.of("_UID", "_FSFTID", "_CRE", "_UPD");

	// ---- Tags of the events (INDIVIDUAL_EVENT_STRUCTURE, FAMILY_EVENT_STRUCTURE, LDS ordinances) ----
	public static final Set<String> INDIVIDUAL_EVENT_TAGS = Set.of("BIRT", "CHR", "DEAT", "BURI", "CREM", TAG_ADOPTION, "BAPM",
		"BARM", "BASM", "BLES", "CHRA", "CONF", "FCOM", "ORDN", "NATU", "EMIG", "IMMI", "CENS", "PROB", "WILL", "GRAD", "RETI",
		TAG_GENERIC_EVENT, "BAPL", "CONL", "ENDL", "INIL", "SLGC");
	/** The events of an individual that are about the individual itself: whoever it is told of is the principal of them, not a witness. */
	public static final Set<String> PRINCIPAL_ONLY_EVENT_TAGS = Set.of("BIRT", "CHR", "BAPM", "DEAT", "BURI", "CREM");
	public static final Set<String> FAMILY_EVENT_TAGS = Set.of("ANUL", "CENS", "DIV", "DIVF", "ENGA", "MARB", "MARC", "MARR",
		"MARL", "MARS", TAG_GENERIC_EVENT, "SLGS");

	// ---- Tipi di evento definiti da FLEF (EventRecord.type) ----
	private static final Set<String> FLEF_EVENT_TYPES = Set.of(EventReader.ENUM_TYPE_BIRTH, EventReader.ENUM_TYPE_ADOPTION, EventReader.ENUM_TYPE_DEATH, EventReader.ENUM_TYPE_CREMATION, EventReader.ENUM_TYPE_BURIAL,
		EventReader.ENUM_TYPE_CORONER_REPORT, EventReader.ENUM_TYPE_ILLNESS, EventReader.ENUM_TYPE_HOSPITALIZATION, EventReader.ENUM_TYPE_MEDICAL_PROCEDURE, EventReader.ENUM_TYPE_ENGAGEMENT, EventReader.ENUM_TYPE_MARRIAGE_BANN, EventReader.ENUM_TYPE_MARRIAGE_CONTRACT,
		EventReader.ENUM_TYPE_MARRIAGE_LICENSE, EventReader.ENUM_TYPE_MARRIAGE_SETTLEMENT, EventReader.ENUM_TYPE_MARRIAGE, EventReader.ENUM_TYPE_SEPARATION, EventReader.ENUM_TYPE_DIVORCE_FILED, EventReader.ENUM_TYPE_DIVORCE_DECREE, EventReader.ENUM_TYPE_DIVORCE, EventReader.ENUM_TYPE_ANNULMENT, EventReader.ENUM_TYPE_EDUCATION,
		EventReader.ENUM_TYPE_GRADUATION, EventReader.ENUM_TYPE_RETIREMENT, EventReader.ENUM_TYPE_MILITARY_INDUCTION, EventReader.ENUM_TYPE_MILITARY_MUSTER_ROLL, EventReader.ENUM_TYPE_MILITARY_SERVICE, EventReader.ENUM_TYPE_MILITARY_AWARD,
		EventReader.ENUM_TYPE_MILITARY_RELEASE, EventReader.ENUM_TYPE_MILITARY_DISCHARGE, EventReader.ENUM_TYPE_MILITARY_RESIGNATION, EventReader.ENUM_TYPE_MILITARY_RETIREMENT, EventReader.ENUM_TYPE_PRISON, EventReader.ENUM_TYPE_PARDON, EventReader.ENUM_TYPE_JURY_DUTY,
		EventReader.ENUM_TYPE_HONOR, EventReader.ENUM_TYPE_BANKRUPTCY, EventReader.ENUM_TYPE_IMMIGRATION, EventReader.ENUM_TYPE_NATURALIZATION, EventReader.ENUM_TYPE_EMIGRATION, EventReader.ENUM_TYPE_DEPORTATION, EventReader.ENUM_TYPE_INTERNMENT, EventReader.ENUM_TYPE_LIBERATION,
		EventReader.ENUM_TYPE_EMANCIPATION, EventReader.ENUM_TYPE_RELOCATION, EventReader.ENUM_TYPE_CENSUS, EventReader.ENUM_TYPE_DEED, EventReader.ENUM_TYPE_ESCROW, EventReader.ENUM_TYPE_CHANCERY, EventReader.ENUM_TYPE_WILL, EventReader.ENUM_TYPE_PROBATE, EventReader.ENUM_TYPE_GUARDIANSHIP);
	// ---- Sinonimi del TYPE di EVEN verso i tipi di evento FLEF ----
	private static final Map<String, String> EVENT_TYPE_SYNONYMS = Map.ofEntries(
		Map.entry("move", EventReader.ENUM_TYPE_RELOCATION),
		Map.entry("moved", EventReader.ENUM_TYPE_RELOCATION),
		Map.entry("military_enlistment", EventReader.ENUM_TYPE_MILITARY_INDUCTION),
		Map.entry("enlistment", EventReader.ENUM_TYPE_MILITARY_INDUCTION),
		Map.entry("military", EventReader.ENUM_TYPE_MILITARY_SERVICE),
		Map.entry("hospitalisation", EventReader.ENUM_TYPE_HOSPITALIZATION),
		Map.entry("medical", EventReader.ENUM_TYPE_MEDICAL_PROCEDURE),
		Map.entry("surgery", EventReader.ENUM_TYPE_MEDICAL_PROCEDURE),
		Map.entry("imprisonment", EventReader.ENUM_TYPE_PRISON),
		Map.entry("banns", EventReader.ENUM_TYPE_MARRIAGE_BANN),
		Map.entry("marriage_banns", EventReader.ENUM_TYPE_MARRIAGE_BANN),
		Map.entry("engaged", EventReader.ENUM_TYPE_ENGAGEMENT),
		Map.entry("divorce_filing", EventReader.ENUM_TYPE_DIVORCE_FILED),
		Map.entry("separated", EventReader.ENUM_TYPE_SEPARATION),
		Map.entry("award", EventReader.ENUM_TYPE_HONOR),
		Map.entry("decoration", EventReader.ENUM_TYPE_HONOR),
		Map.entry("incarceration", EventReader.ENUM_TYPE_PRISON),
		Map.entry("degree", EventReader.ENUM_TYPE_GRADUATION),
		Map.entry("probate", EventReader.ENUM_TYPE_PROBATE));
	// ---- TYPE di EVEN/FACT che FLEF rappresenta altrove ----
	/** A stay in a retirement home: a residence of the individual. */
	public static final String FACT_TYPE_RETIREMENT_HOME = "retirement_home";
	/** The individual was named after somebody: a note of the individual. */
	public static final String FACT_TYPE_NAMED_AFTER = "named_after";
	/** The individual belongs to a club, a party, a lodge: a group, and a {@code group_member} relationship to it. */
	public static final String FACT_TYPE_MEMBERSHIP = "membership";
	/** The value is the other twin: an {@code associate} relationship with this role. */
	public static final String FACT_TYPE_TWIN = "twin";
	/** The value is the midwife of the birth of the individual: a participation in the birth with this role. */
	public static final String FACT_TYPE_MIDWIFE = "midwife";
	/** EVEN/FACT types that are names of the individual: they become a {@code PersonalNameStructure} with this name part type. */
	public static final Map<String, String> NAME_PART_FACT_TYPES = Map.of(
		NameReader.ENUM_PART_TYPE_FAMILY_NICKNAME, NameReader.ENUM_PART_TYPE_FAMILY_NICKNAME,
		NameReader.ENUM_PART_TYPE_NICKNAME, NameReader.ENUM_PART_TYPE_NICKNAME);
	/**
	 * EVEN/FACT types that are attributes of the individual (the FLEF types of IndividualAttributeRecord, and their synonyms):
	 * they become an {@code IndividualAttributeRecord} of this type.
	 */
	public static final Map<String, String> ATTRIBUTE_FACT_TYPES = Map.ofEntries(
		Map.entry("family_address", IndividualAttributeReader.ENUM_TYPE_RESIDENCE),
		Map.entry("address", IndividualAttributeReader.ENUM_TYPE_RESIDENCE),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_RESIDENCE, IndividualAttributeReader.ENUM_TYPE_RESIDENCE),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_CHARACTERISTIC, IndividualAttributeReader.ENUM_TYPE_CHARACTERISTIC),
		Map.entry("physical_description", IndividualAttributeReader.ENUM_TYPE_CHARACTERISTIC),
		Map.entry("description", IndividualAttributeReader.ENUM_TYPE_CHARACTERISTIC),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_OCCUPATION, IndividualAttributeReader.ENUM_TYPE_OCCUPATION),
		Map.entry("profession", IndividualAttributeReader.ENUM_TYPE_OCCUPATION),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_POSSESSION, IndividualAttributeReader.ENUM_TYPE_POSSESSION),
		Map.entry("property", IndividualAttributeReader.ENUM_TYPE_POSSESSION),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_MILITARY_RANK, IndividualAttributeReader.ENUM_TYPE_MILITARY_RANK),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_CASTE, IndividualAttributeReader.ENUM_TYPE_CASTE),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_SOCIAL_CLASS, IndividualAttributeReader.ENUM_TYPE_SOCIAL_CLASS),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_ETHNICITY, IndividualAttributeReader.ENUM_TYPE_ETHNICITY),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_CITIZENSHIP, IndividualAttributeReader.ENUM_TYPE_CITIZENSHIP),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_NATIONALITY, IndividualAttributeReader.ENUM_TYPE_NATIONALITY),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_NATIONAL_ID, IndividualAttributeReader.ENUM_TYPE_NATIONAL_ID),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_TITLE, IndividualAttributeReader.ENUM_TYPE_TITLE),
		Map.entry("nobility_title", IndividualAttributeReader.ENUM_TYPE_TITLE),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_CHILDREN_COUNT, IndividualAttributeReader.ENUM_TYPE_CHILDREN_COUNT),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_MARRIAGES_COUNT, IndividualAttributeReader.ENUM_TYPE_MARRIAGES_COUNT),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_RELIGION, IndividualAttributeReader.ENUM_TYPE_RELIGION),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_LANGUAGE, IndividualAttributeReader.ENUM_TYPE_LANGUAGE),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_LITERACY, IndividualAttributeReader.ENUM_TYPE_LITERACY),
		Map.entry(IndividualAttributeReader.ENUM_TYPE_APPRENTICESHIP, IndividualAttributeReader.ENUM_TYPE_APPRENTICESHIP),
		Map.entry(FACT_TYPE_RETIREMENT_HOME, IndividualAttributeReader.ENUM_TYPE_RESIDENCE));
	/**
	 * The EVEN/FACT types of {@link #ATTRIBUTE_FACT_TYPES} that are a kind of the FLEF type, not a synonym of it: the TYPE of the file
	 * is kept as a note of the attribute.
	 */
	public static final Set<String> LABELLED_ATTRIBUTE_FACT_TYPES = Set.of(FACT_TYPE_RETIREMENT_HOME);
	/** EVEN types of a family that are attributes of the family: they become a {@code GroupAttributeRecord} of this type. */
	public static final Map<String, String> GROUP_ATTRIBUTE_FACT_TYPES = Map.of(
		"family_address", IndividualAttributeReader.ENUM_TYPE_RESIDENCE,
		"address", IndividualAttributeReader.ENUM_TYPE_RESIDENCE,
		IndividualAttributeReader.ENUM_TYPE_RESIDENCE, IndividualAttributeReader.ENUM_TYPE_RESIDENCE,
		IndividualAttributeReader.ENUM_TYPE_RELIGION, IndividualAttributeReader.ENUM_TYPE_RELIGION,
		IndividualAttributeReader.ENUM_TYPE_LANGUAGE, IndividualAttributeReader.ENUM_TYPE_LANGUAGE,
		IndividualAttributeReader.ENUM_TYPE_SOCIAL_CLASS, IndividualAttributeReader.ENUM_TYPE_SOCIAL_CLASS);

	/** What a token that would start with a digit is prefixed with, as a custom value starts with a letter. */
	private static final String CUSTOM_TOKEN_DIGIT_PREFIX = "x_";
	private static final Pattern PATTERN_NON_TOKEN = Pattern.compile("[^a-z0-9]+");
	private static final Pattern PATTERN_DIACRITICS = Pattern.compile("\\p{M}+");
	/** Maximum number of words of a TYPE that is still a type and not a description. */
	private static final int MAX_TYPE_WORDS = 4;

	// ---- Eventi individuali e familiari ----
	public static final Map<String, String> EVENT_MAP;
	// ---- Attributi individuali ----
	public static final Map<String, String> ATTRIBUTE_MAP;
	// ---- Alfabetizzazione (EDUC che dichiara la capacita' di scrivere/leggere) ----
	private static final Map<String, String> LITERACY_MAP = Map.of(
		"can write", IndividualAttributeReader.ENUM_LITERACY_LITERATE,
		"can read", IndividualAttributeReader.ENUM_LITERACY_LITERATE,
		"can read and write", IndividualAttributeReader.ENUM_LITERACY_LITERATE,
		"cannot write", IndividualAttributeReader.ENUM_LITERACY_ILLITERATE,
		"can not write", IndividualAttributeReader.ENUM_LITERACY_ILLITERATE,
		"cannot read", IndividualAttributeReader.ENUM_LITERACY_ILLITERATE,
		"can not read", IndividualAttributeReader.ENUM_LITERACY_ILLITERATE,
		"cannot read or write", IndividualAttributeReader.ENUM_LITERACY_ILLITERATE);
	// ---- Sesso ----
	private static final Map<String, String> SEX_MAP = new HashMap<>();
	// ---- Tipo di media (SourceRecord.media_type) ----
	private static final Map<String, String> MEDIA_TYPE_MAP = new HashMap<>();
	// ---- Genere documentale (SourceRecord.kind) ----
	private static final Map<String, String> SOURCE_KIND_MAP = new HashMap<>();
	/** The roles that are a kinship (the GEDCOM 7 ones, and the words that say the same). */
	private static final Set<String> KINSHIP_ROLES = Set.of("CHIL", "CHILD", "SON", "DAUGHTER", "FATH", "FATHER", "MOTH", "MOTHER", "PARENT",
		"HUSB", "HUSBAND", "WIFE", "SPOU", "SPOUSE", "PARTNER", "SIBLING", "BROTHER", "SISTER", "GRANDFATHER", "GRANDMOTHER", "GRANDPARENT",
		"GRANDCHILD", "GRANDSON", "GRANDDAUGHTER", "UNCLE", "AUNT", "NEPHEW", "NIECE", "COUSIN", "FATHER_IN_LAW", "MOTHER_IN_LAW",
		"SON_IN_LAW", "DAUGHTER_IN_LAW", "BROTHER_IN_LAW", "SISTER_IN_LAW", "STEPFATHER", "STEPMOTHER", "STEPSON", "STEPDAUGHTER",
		"FIGLIO", "FIGLIA", "PADRE", "MADRE", "MARITO", "MOGLIE", "CONIUGE", "FRATELLO", "SORELLA", "NONNO", "NONNA", "ZIO", "ZIA", "CUGINO",
		"CUGINA", "NIPOTE", "SUOCERO", "SUOCERA", "GENERO", "NUORA", "COGNATO", "COGNATA");
	// ---- Ruolo in event_participation ----
	public static final Map<String, String> ROLE_MAP;
	// ---- Livello privacy ----
	private static final Map<String, String> PRIVACY_LEVEL_MAP = new HashMap<>();

	static{
		final Map<String, String> eventMap = new HashMap<>();
		final Map<String, String> attributeMap = new HashMap<>();
		final Map<String, String> roleMap = new HashMap<>();

		// ------------------------------
		// Eventi (EVENT_MAP)
		// ------------------------------
		// religious events have no FLEF type: they are written as custom types
		eventMap.put("BIRT", EventReader.ENUM_TYPE_BIRTH);
		eventMap.put("CHR", "christening");
		eventMap.put("DEAT", EventReader.ENUM_TYPE_DEATH);
		eventMap.put("BURI", EventReader.ENUM_TYPE_BURIAL);
		eventMap.put("CREM", EventReader.ENUM_TYPE_CREMATION);
		eventMap.put(TAG_ADOPTION, EventReader.ENUM_TYPE_ADOPTION);
		eventMap.put("BAPM", "baptism");
		eventMap.put("BARM", "bar_mitzvah");
		eventMap.put("BASM", "bat_mitzvah");
		eventMap.put("BLES", "blessing");
		eventMap.put("CHRA", "adult_christening");
		eventMap.put("CONF", "confirmation");
		eventMap.put("FCOM", "first_communion");
		eventMap.put("ORDN", "ordination");
		eventMap.put("NATU", EventReader.ENUM_TYPE_NATURALIZATION);
		eventMap.put("EMIG", EventReader.ENUM_TYPE_EMIGRATION);
		eventMap.put("IMMI", EventReader.ENUM_TYPE_IMMIGRATION);
		eventMap.put("CENS", EventReader.ENUM_TYPE_CENSUS);
		eventMap.put("PROB", EventReader.ENUM_TYPE_PROBATE);
		eventMap.put("WILL", EventReader.ENUM_TYPE_WILL);
		eventMap.put("GRAD", EventReader.ENUM_TYPE_GRADUATION);
		eventMap.put("RETI", EventReader.ENUM_TYPE_RETIREMENT);
		eventMap.put("MARR", EventReader.ENUM_TYPE_MARRIAGE);
		eventMap.put("DIV", EventReader.ENUM_TYPE_DIVORCE);
		eventMap.put("DIVF", EventReader.ENUM_TYPE_DIVORCE_FILED);
		eventMap.put("ANUL", EventReader.ENUM_TYPE_ANNULMENT);
		eventMap.put("ENGA", EventReader.ENUM_TYPE_ENGAGEMENT);
		eventMap.put("MARB", EventReader.ENUM_TYPE_MARRIAGE_BANN);
		eventMap.put("MARC", EventReader.ENUM_TYPE_MARRIAGE_CONTRACT);
		eventMap.put("MARL", EventReader.ENUM_TYPE_MARRIAGE_LICENSE);
		eventMap.put("MARS", EventReader.ENUM_TYPE_MARRIAGE_SETTLEMENT);
		// LDS ordinances
		eventMap.put("BAPL", "lds_baptism");
		eventMap.put("CONL", "lds_confirmation");
		eventMap.put("ENDL", "lds_endowment");
		eventMap.put("INIL", "lds_initiatory");
		eventMap.put("SLGC", "lds_child_sealing");
		eventMap.put("SLGS", "lds_spouse_sealing");
		eventMap.put(TAG_GENERIC_EVENT, "event");

		// ------------------------------
		// Attributi (ATTRIBUTE_MAP)
		// ------------------------------
		attributeMap.put("CAST", IndividualAttributeReader.ENUM_TYPE_CASTE);
		attributeMap.put("DSCR", IndividualAttributeReader.ENUM_TYPE_CHARACTERISTIC);
		attributeMap.put("EDUC", IndividualAttributeReader.ENUM_TYPE_EDUCATION);
		attributeMap.put("IDNO", IndividualAttributeReader.ENUM_TYPE_NATIONAL_ID);
		attributeMap.put("NATI", IndividualAttributeReader.ENUM_TYPE_NATIONALITY);
		attributeMap.put("NCHI", IndividualAttributeReader.ENUM_TYPE_CHILDREN_COUNT);
		attributeMap.put("NMR", IndividualAttributeReader.ENUM_TYPE_MARRIAGES_COUNT);
		attributeMap.put("OCCU", IndividualAttributeReader.ENUM_TYPE_OCCUPATION);
		attributeMap.put("PROP", IndividualAttributeReader.ENUM_TYPE_POSSESSION);
		attributeMap.put("RELI", IndividualAttributeReader.ENUM_TYPE_RELIGION);
		attributeMap.put("RESI", IndividualAttributeReader.ENUM_TYPE_RESIDENCE);
		attributeMap.put("SSN", IndividualAttributeReader.ENUM_TYPE_NATIONAL_ID);
		attributeMap.put(TAG_TITLE, IndividualAttributeReader.ENUM_TYPE_TITLE);
		attributeMap.put(TAG_GENERIC_FACT, "fact");

		// ------------------------------
		// Sesso
		// ------------------------------
		SEX_MAP.put("M", IndividualReader.ENUM_SEX_MALE);
		SEX_MAP.put("F", IndividualReader.ENUM_SEX_FEMALE);
		SEX_MAP.put("U", IndividualReader.ENUM_SEX_UNKNOWN);
		SEX_MAP.put("X", IndividualReader.ENUM_SEX_UNKNOWN);

		// ------------------------------
		// Media type
		// ------------------------------
		SOURCE_KIND_MAP.put("civil", SourceReader.ENUM_KIND_CIVIL_REGISTRATION);
		SOURCE_KIND_MAP.put("civil_record", SourceReader.ENUM_KIND_CIVIL_REGISTRATION);
		SOURCE_KIND_MAP.put("civil_records", SourceReader.ENUM_KIND_CIVIL_REGISTRATION);
		SOURCE_KIND_MAP.put("civil_registry", SourceReader.ENUM_KIND_CIVIL_REGISTRATION);
		SOURCE_KIND_MAP.put("vital", SourceReader.ENUM_KIND_CIVIL_REGISTRATION);
		SOURCE_KIND_MAP.put("vital_record", SourceReader.ENUM_KIND_CIVIL_REGISTRATION);
		SOURCE_KIND_MAP.put("vital_records", SourceReader.ENUM_KIND_CIVIL_REGISTRATION);
		SOURCE_KIND_MAP.put("birth_record", SourceReader.ENUM_KIND_CIVIL_REGISTRATION);
		SOURCE_KIND_MAP.put("birth_certificate", SourceReader.ENUM_KIND_CIVIL_REGISTRATION);
		SOURCE_KIND_MAP.put("marriage_record", SourceReader.ENUM_KIND_CIVIL_REGISTRATION);
		SOURCE_KIND_MAP.put("marriage_certificate", SourceReader.ENUM_KIND_CIVIL_REGISTRATION);
		SOURCE_KIND_MAP.put("death_record", SourceReader.ENUM_KIND_CIVIL_REGISTRATION);
		SOURCE_KIND_MAP.put("death_certificate", SourceReader.ENUM_KIND_CIVIL_REGISTRATION);
		SOURCE_KIND_MAP.put("certificate", SourceReader.ENUM_KIND_CIVIL_REGISTRATION);
		SOURCE_KIND_MAP.put("registry_office", SourceReader.ENUM_KIND_CIVIL_REGISTRATION);
		SOURCE_KIND_MAP.put("religious", SourceReader.ENUM_KIND_CHURCH_REGISTER);
		SOURCE_KIND_MAP.put("church", SourceReader.ENUM_KIND_CHURCH_REGISTER);
		SOURCE_KIND_MAP.put("parish", SourceReader.ENUM_KIND_CHURCH_REGISTER);
		SOURCE_KIND_MAP.put("parish_register", SourceReader.ENUM_KIND_CHURCH_REGISTER);
		SOURCE_KIND_MAP.put("parish_record", SourceReader.ENUM_KIND_CHURCH_REGISTER);
		SOURCE_KIND_MAP.put("parish_records", SourceReader.ENUM_KIND_CHURCH_REGISTER);
		SOURCE_KIND_MAP.put("church_record", SourceReader.ENUM_KIND_CHURCH_REGISTER);
		SOURCE_KIND_MAP.put("church_records", SourceReader.ENUM_KIND_CHURCH_REGISTER);
		SOURCE_KIND_MAP.put("baptism", SourceReader.ENUM_KIND_CHURCH_REGISTER);
		SOURCE_KIND_MAP.put("baptismal_record", SourceReader.ENUM_KIND_CHURCH_REGISTER);
		SOURCE_KIND_MAP.put("baptism_record", SourceReader.ENUM_KIND_CHURCH_REGISTER);
		SOURCE_KIND_MAP.put("baptism_register", SourceReader.ENUM_KIND_CHURCH_REGISTER);
		SOURCE_KIND_MAP.put("marriage_register", SourceReader.ENUM_KIND_CHURCH_REGISTER);
		SOURCE_KIND_MAP.put("burial_register", SourceReader.ENUM_KIND_CHURCH_REGISTER);
		SOURCE_KIND_MAP.put("ecclesiastical", SourceReader.ENUM_KIND_CHURCH_REGISTER);
		SOURCE_KIND_MAP.put("census_record", SourceReader.ENUM_KIND_CENSUS);
		SOURCE_KIND_MAP.put("census_records", SourceReader.ENUM_KIND_CENSUS);
		SOURCE_KIND_MAP.put("enumeration", SourceReader.ENUM_KIND_CENSUS);
		SOURCE_KIND_MAP.put("census_return", SourceReader.ENUM_KIND_CENSUS);
		SOURCE_KIND_MAP.put("deeds", SourceReader.ENUM_KIND_DEED);
		SOURCE_KIND_MAP.put("land_record", SourceReader.ENUM_KIND_DEED);
		SOURCE_KIND_MAP.put("land_records", SourceReader.ENUM_KIND_DEED);
		SOURCE_KIND_MAP.put("land_deed", SourceReader.ENUM_KIND_DEED);
		SOURCE_KIND_MAP.put("property_record", SourceReader.ENUM_KIND_DEED);
		SOURCE_KIND_MAP.put("conveyance", SourceReader.ENUM_KIND_DEED);
		SOURCE_KIND_MAP.put("will", SourceReader.ENUM_KIND_WILL_PROBATE);
		SOURCE_KIND_MAP.put("wills", SourceReader.ENUM_KIND_WILL_PROBATE);
		SOURCE_KIND_MAP.put("probate", SourceReader.ENUM_KIND_WILL_PROBATE);
		SOURCE_KIND_MAP.put("estate", SourceReader.ENUM_KIND_WILL_PROBATE);
		SOURCE_KIND_MAP.put("testament", SourceReader.ENUM_KIND_WILL_PROBATE);
		SOURCE_KIND_MAP.put("inventory", SourceReader.ENUM_KIND_WILL_PROBATE);
		SOURCE_KIND_MAP.put("court", SourceReader.ENUM_KIND_COURT_RECORD);
		SOURCE_KIND_MAP.put("court_records", SourceReader.ENUM_KIND_COURT_RECORD);
		SOURCE_KIND_MAP.put("court_case", SourceReader.ENUM_KIND_COURT_RECORD);
		SOURCE_KIND_MAP.put("judgment", SourceReader.ENUM_KIND_COURT_RECORD);
		SOURCE_KIND_MAP.put("legal_record", SourceReader.ENUM_KIND_COURT_RECORD);
		SOURCE_KIND_MAP.put("military", SourceReader.ENUM_KIND_MILITARY_RECORD);
		SOURCE_KIND_MAP.put("military_records", SourceReader.ENUM_KIND_MILITARY_RECORD);
		SOURCE_KIND_MAP.put("service_record", SourceReader.ENUM_KIND_MILITARY_RECORD);
		SOURCE_KIND_MAP.put("pension", SourceReader.ENUM_KIND_MILITARY_RECORD);
		SOURCE_KIND_MAP.put("draft", SourceReader.ENUM_KIND_MILITARY_RECORD);
		SOURCE_KIND_MAP.put("draft_card", SourceReader.ENUM_KIND_MILITARY_RECORD);
		SOURCE_KIND_MAP.put("enlistment", SourceReader.ENUM_KIND_MILITARY_RECORD);
		SOURCE_KIND_MAP.put("muster_roll", SourceReader.ENUM_KIND_MILITARY_RECORD);
		SOURCE_KIND_MAP.put("school", SourceReader.ENUM_KIND_SCHOOL_RECORD);
		SOURCE_KIND_MAP.put("school_records", SourceReader.ENUM_KIND_SCHOOL_RECORD);
		SOURCE_KIND_MAP.put("education", SourceReader.ENUM_KIND_SCHOOL_RECORD);
		SOURCE_KIND_MAP.put("educational_record", SourceReader.ENUM_KIND_SCHOOL_RECORD);
		SOURCE_KIND_MAP.put("university", SourceReader.ENUM_KIND_SCHOOL_RECORD);
		SOURCE_KIND_MAP.put("matriculation", SourceReader.ENUM_KIND_SCHOOL_RECORD);
		SOURCE_KIND_MAP.put("alumni", SourceReader.ENUM_KIND_SCHOOL_RECORD);
		SOURCE_KIND_MAP.put("yearbook", SourceReader.ENUM_KIND_SCHOOL_RECORD);
		SOURCE_KIND_MAP.put("immigration_record", SourceReader.ENUM_KIND_IMMIGRATION);
		SOURCE_KIND_MAP.put("naturalization", SourceReader.ENUM_KIND_IMMIGRATION);
		SOURCE_KIND_MAP.put("passenger_list", SourceReader.ENUM_KIND_IMMIGRATION);
		SOURCE_KIND_MAP.put("ship_manifest", SourceReader.ENUM_KIND_IMMIGRATION);
		SOURCE_KIND_MAP.put("manifest", SourceReader.ENUM_KIND_IMMIGRATION);
		SOURCE_KIND_MAP.put("emigration", SourceReader.ENUM_KIND_IMMIGRATION);
		SOURCE_KIND_MAP.put("border_crossing", SourceReader.ENUM_KIND_IMMIGRATION);
		SOURCE_KIND_MAP.put("tax", SourceReader.ENUM_KIND_TAX_ROLL);
		SOURCE_KIND_MAP.put("tax_record", SourceReader.ENUM_KIND_TAX_ROLL);
		SOURCE_KIND_MAP.put("tax_records", SourceReader.ENUM_KIND_TAX_ROLL);
		SOURCE_KIND_MAP.put("tax_list", SourceReader.ENUM_KIND_TAX_ROLL);
		SOURCE_KIND_MAP.put("cadastre", SourceReader.ENUM_KIND_TAX_ROLL);
		SOURCE_KIND_MAP.put("city_directory", SourceReader.ENUM_KIND_DIRECTORY);
		SOURCE_KIND_MAP.put("telephone_directory", SourceReader.ENUM_KIND_DIRECTORY);
		SOURCE_KIND_MAP.put("phone_book", SourceReader.ENUM_KIND_DIRECTORY);
		SOURCE_KIND_MAP.put("newspaper_article", SourceReader.ENUM_KIND_NEWSPAPER);
		SOURCE_KIND_MAP.put("obituary", SourceReader.ENUM_KIND_NEWSPAPER);
		SOURCE_KIND_MAP.put("obituaries", SourceReader.ENUM_KIND_NEWSPAPER);
		SOURCE_KIND_MAP.put("news", SourceReader.ENUM_KIND_NEWSPAPER);
		SOURCE_KIND_MAP.put("magazine", SourceReader.ENUM_KIND_PERIODICAL);
		SOURCE_KIND_MAP.put("journal", SourceReader.ENUM_KIND_PERIODICAL);
		SOURCE_KIND_MAP.put("bulletin", SourceReader.ENUM_KIND_PERIODICAL);
		SOURCE_KIND_MAP.put("serial", SourceReader.ENUM_KIND_PERIODICAL);
		SOURCE_KIND_MAP.put("books", SourceReader.ENUM_KIND_BOOK);
		SOURCE_KIND_MAP.put("published_book", SourceReader.ENUM_KIND_BOOK);
		SOURCE_KIND_MAP.put("publication", SourceReader.ENUM_KIND_BOOK);
		SOURCE_KIND_MAP.put("monograph", SourceReader.ENUM_KIND_BOOK);
		SOURCE_KIND_MAP.put("family_history", SourceReader.ENUM_KIND_BOOK);
		SOURCE_KIND_MAP.put("local_history", SourceReader.ENUM_KIND_BOOK);
		SOURCE_KIND_MAP.put("cemetery", SourceReader.ENUM_KIND_CEMETERY_RECORD);
		SOURCE_KIND_MAP.put("gravestone", SourceReader.ENUM_KIND_CEMETERY_RECORD);
		SOURCE_KIND_MAP.put("headstone", SourceReader.ENUM_KIND_CEMETERY_RECORD);
		SOURCE_KIND_MAP.put("tombstone", SourceReader.ENUM_KIND_CEMETERY_RECORD);
		SOURCE_KIND_MAP.put("grave", SourceReader.ENUM_KIND_CEMETERY_RECORD);
		SOURCE_KIND_MAP.put("burial", SourceReader.ENUM_KIND_CEMETERY_RECORD);
		SOURCE_KIND_MAP.put("burial_record", SourceReader.ENUM_KIND_CEMETERY_RECORD);
		SOURCE_KIND_MAP.put("funeral", SourceReader.ENUM_KIND_CEMETERY_RECORD);
		SOURCE_KIND_MAP.put("letter", SourceReader.ENUM_KIND_CORRESPONDENCE);
		SOURCE_KIND_MAP.put("letters", SourceReader.ENUM_KIND_CORRESPONDENCE);
		SOURCE_KIND_MAP.put("email", SourceReader.ENUM_KIND_CORRESPONDENCE);
		SOURCE_KIND_MAP.put("postcard", SourceReader.ENUM_KIND_CORRESPONDENCE);
		SOURCE_KIND_MAP.put("journal_personal", SourceReader.ENUM_KIND_DIARY);
		SOURCE_KIND_MAP.put("memoir", SourceReader.ENUM_KIND_DIARY);
		SOURCE_KIND_MAP.put("bible", SourceReader.ENUM_KIND_DIARY);
		SOURCE_KIND_MAP.put("family_bible", SourceReader.ENUM_KIND_DIARY);
		SOURCE_KIND_MAP.put("notebook", SourceReader.ENUM_KIND_DIARY);
		SOURCE_KIND_MAP.put("oral_history", SourceReader.ENUM_KIND_ORAL);
		SOURCE_KIND_MAP.put("interview", SourceReader.ENUM_KIND_ORAL);
		SOURCE_KIND_MAP.put("oral_tradition", SourceReader.ENUM_KIND_ORAL);
		SOURCE_KIND_MAP.put("testimony", SourceReader.ENUM_KIND_ORAL);
		SOURCE_KIND_MAP.put("recollection", SourceReader.ENUM_KIND_ORAL);
		SOURCE_KIND_MAP.put("web", SourceReader.ENUM_KIND_WEBSITE);
		SOURCE_KIND_MAP.put("web_page", SourceReader.ENUM_KIND_WEBSITE);
		SOURCE_KIND_MAP.put("webpage", SourceReader.ENUM_KIND_WEBSITE);
		SOURCE_KIND_MAP.put("internet", SourceReader.ENUM_KIND_WEBSITE);
		SOURCE_KIND_MAP.put("online", SourceReader.ENUM_KIND_WEBSITE);
		SOURCE_KIND_MAP.put("online_database", SourceReader.ENUM_KIND_WEBSITE);
		SOURCE_KIND_MAP.put("database_online", SourceReader.ENUM_KIND_WEBSITE);
		SOURCE_KIND_MAP.put("url", SourceReader.ENUM_KIND_WEBSITE);
		SOURCE_KIND_MAP.put("maps", SourceReader.ENUM_KIND_MAP);
		SOURCE_KIND_MAP.put("atlas", SourceReader.ENUM_KIND_MAP);
		SOURCE_KIND_MAP.put("plan", SourceReader.ENUM_KIND_MAP);
		SOURCE_KIND_MAP.put("photo", SourceReader.ENUM_KIND_PHOTOGRAPH);
		SOURCE_KIND_MAP.put("photos", SourceReader.ENUM_KIND_PHOTOGRAPH);
		SOURCE_KIND_MAP.put("photographs", SourceReader.ENUM_KIND_PHOTOGRAPH);
		SOURCE_KIND_MAP.put("picture", SourceReader.ENUM_KIND_PHOTOGRAPH);
		SOURCE_KIND_MAP.put("portrait", SourceReader.ENUM_KIND_PHOTOGRAPH);
		SOURCE_KIND_MAP.put("art", SourceReader.ENUM_KIND_ARTWORK);
		SOURCE_KIND_MAP.put("painting", SourceReader.ENUM_KIND_ARTWORK);
		SOURCE_KIND_MAP.put("drawing", SourceReader.ENUM_KIND_ARTWORK);
		SOURCE_KIND_MAP.put("sculpture", SourceReader.ENUM_KIND_ARTWORK);
		SOURCE_KIND_MAP.put("recording", SourceReader.ENUM_KIND_AUDIO);
		SOURCE_KIND_MAP.put("audio_recording", SourceReader.ENUM_KIND_AUDIO);
		SOURCE_KIND_MAP.put("sound", SourceReader.ENUM_KIND_AUDIO);
		SOURCE_KIND_MAP.put("film", SourceReader.ENUM_KIND_VIDEO);
		SOURCE_KIND_MAP.put("movie", SourceReader.ENUM_KIND_VIDEO);
		SOURCE_KIND_MAP.put("video_recording", SourceReader.ENUM_KIND_VIDEO);
		SOURCE_KIND_MAP.put("handwritten_document", SourceReader.ENUM_KIND_MANUSCRIPT);
		SOURCE_KIND_MAP.put("trademark", SourceReader.ENUM_KIND_PATENT);
		SOURCE_KIND_MAP.put("passport", SourceReader.ENUM_KIND_IDENTIFICATION);
		SOURCE_KIND_MAP.put("id", SourceReader.ENUM_KIND_IDENTIFICATION);
		SOURCE_KIND_MAP.put("id_card", SourceReader.ENUM_KIND_IDENTIFICATION);
		SOURCE_KIND_MAP.put("identity_card", SourceReader.ENUM_KIND_IDENTIFICATION);
		SOURCE_KIND_MAP.put("driver_license", SourceReader.ENUM_KIND_IDENTIFICATION);
		SOURCE_KIND_MAP.put("index", SourceReader.ENUM_KIND_COMPILATION);
		SOURCE_KIND_MAP.put("transcription", SourceReader.ENUM_KIND_COMPILATION);
		SOURCE_KIND_MAP.put("abstract", SourceReader.ENUM_KIND_COMPILATION);
		SOURCE_KIND_MAP.put("compiled_genealogy", SourceReader.ENUM_KIND_COMPILATION);
		SOURCE_KIND_MAP.put("derivative", SourceReader.ENUM_KIND_COMPILATION);
		SOURCE_KIND_MAP.put("genealogy", SourceReader.ENUM_KIND_COMPILATION);
		SOURCE_KIND_MAP.put("database_compiled", SourceReader.ENUM_KIND_COMPILATION);
		SOURCE_KIND_MAP.put("artefact", SourceReader.ENUM_KIND_ARTIFACT);
		SOURCE_KIND_MAP.put("object", SourceReader.ENUM_KIND_ARTIFACT);
		SOURCE_KIND_MAP.put("heirloom", SourceReader.ENUM_KIND_ARTIFACT);
		SOURCE_KIND_MAP.put("memorabilia", SourceReader.ENUM_KIND_ARTIFACT);
		for(final String kind : SourceReader.KINDS)
			SOURCE_KIND_MAP.put(kind, kind);
		MEDIA_TYPE_MAP.put("AUDIO", SourceReader.ENUM_MEDIA_TYPE_AUDIO);
		MEDIA_TYPE_MAP.put("BOOK", SourceReader.ENUM_MEDIA_TYPE_BOOK);
		MEDIA_TYPE_MAP.put("CARD", SourceReader.ENUM_MEDIA_TYPE_CARD);
		MEDIA_TYPE_MAP.put("ELECTRONIC", SourceReader.ENUM_MEDIA_TYPE_ELECTRONIC);
		MEDIA_TYPE_MAP.put("FICHE", SourceReader.ENUM_MEDIA_TYPE_FICHE);
		MEDIA_TYPE_MAP.put("FILM", SourceReader.ENUM_MEDIA_TYPE_FILM);
		MEDIA_TYPE_MAP.put("MAGAZINE", SourceReader.ENUM_MEDIA_TYPE_MAGAZINE);
		MEDIA_TYPE_MAP.put("MANUSCRIPT", SourceReader.ENUM_MEDIA_TYPE_MANUSCRIPT);
		MEDIA_TYPE_MAP.put("MAP", SourceReader.ENUM_MEDIA_TYPE_MAP);
		MEDIA_TYPE_MAP.put("NEWSPAPER", SourceReader.ENUM_MEDIA_TYPE_NEWSPAPER);
		MEDIA_TYPE_MAP.put("PHOTO", SourceReader.ENUM_MEDIA_TYPE_PHOTO);
		MEDIA_TYPE_MAP.put("TOMBSTONE", SourceReader.ENUM_MEDIA_TYPE_TOMBSTONE);
		MEDIA_TYPE_MAP.put("VIDEO", SourceReader.ENUM_MEDIA_TYPE_VIDEO);

		// ------------------------------
		// Roles
		// ------------------------------
		roleMap.put("CHILD", EventParticipationReader.ENUM_ROLE_PRINCIPAL);
		roleMap.put("PARENT", EventParticipationReader.ENUM_ROLE_PRINCIPAL);
		roleMap.put("PRINCIPAL", EventParticipationReader.ENUM_ROLE_PRINCIPAL);
		roleMap.put("SPOUSE", EventParticipationReader.ENUM_ROLE_PRINCIPAL);
		roleMap.put("SPONSOR", EventParticipationReader.ENUM_ROLE_SPONSOR);
		roleMap.put("POWER_OF_ATTORNEY", EventParticipationReader.ENUM_ROLE_POWER_OF_ATTORNEY);
		roleMap.put("PRISONER", EventParticipationReader.ENUM_ROLE_PRISONER);
		roleMap.put("WITNESS", EventParticipationReader.ENUM_ROLE_WITNESS);
		roleMap.put("OFFICIANT", EventParticipationReader.ENUM_ROLE_OFFICIANT);
		roleMap.put("DECLARANT", EventParticipationReader.ENUM_ROLE_INFORMANT);
		roleMap.put("INFORMANT", EventParticipationReader.ENUM_ROLE_INFORMANT);
		roleMap.put("EXECUTOR", EventParticipationReader.ENUM_ROLE_EXECUTOR);
		roleMap.put("GRANTOR", EventParticipationReader.ENUM_ROLE_GRANTOR);
		roleMap.put("GRANTEE", EventParticipationReader.ENUM_ROLE_GRANTEE);
		roleMap.put("LANDLORD", EventParticipationReader.ENUM_ROLE_LANDLORD);
		roleMap.put("TENANT", EventParticipationReader.ENUM_ROLE_TENANT);
		roleMap.put("SOLDIER", EventParticipationReader.ENUM_ROLE_SOLDIER);
		roleMap.put("COMMANDER", EventParticipationReader.ENUM_ROLE_COMMANDER);
		roleMap.put("VICTIM", EventParticipationReader.ENUM_ROLE_VICTIM);
		roleMap.put("SURVIVOR", EventParticipationReader.ENUM_ROLE_SURVIVOR);
		roleMap.put("ACCUSED", EventParticipationReader.ENUM_ROLE_ACCUSED);
		roleMap.put("JUDGE", EventParticipationReader.ENUM_ROLE_JUDGE);
		roleMap.put("PROPERTY", EventParticipationReader.ENUM_ROLE_PROPERTY);
		// the obvious synonyms (English and Italian)
		roleMap.put("MIDWIFE", EventParticipationReader.ENUM_ROLE_MIDWIFE);
		roleMap.put("LEVATRICE", EventParticipationReader.ENUM_ROLE_MIDWIFE);
		roleMap.put("OSTETRICA", EventParticipationReader.ENUM_ROLE_MIDWIFE);
		roleMap.put("SELLER", EventParticipationReader.ENUM_ROLE_GRANTOR);
		roleMap.put("VENDOR", EventParticipationReader.ENUM_ROLE_GRANTOR);
		roleMap.put("DONOR", EventParticipationReader.ENUM_ROLE_GRANTOR);
		roleMap.put("VENDITORE", EventParticipationReader.ENUM_ROLE_GRANTOR);
		roleMap.put("DONANTE", EventParticipationReader.ENUM_ROLE_GRANTOR);
		roleMap.put("BUYER", EventParticipationReader.ENUM_ROLE_GRANTEE);
		roleMap.put("PURCHASER", EventParticipationReader.ENUM_ROLE_GRANTEE);
		roleMap.put("DONEE", EventParticipationReader.ENUM_ROLE_GRANTEE);
		roleMap.put("ACQUIRENTE", EventParticipationReader.ENUM_ROLE_GRANTEE);
		roleMap.put("COMPRATORE", EventParticipationReader.ENUM_ROLE_GRANTEE);
		roleMap.put("DONATARIO", EventParticipationReader.ENUM_ROLE_GRANTEE);
		roleMap.put("LESSOR", EventParticipationReader.ENUM_ROLE_LANDLORD);
		roleMap.put("LOCATORE", EventParticipationReader.ENUM_ROLE_LANDLORD);
		roleMap.put("LESSEE", EventParticipationReader.ENUM_ROLE_TENANT);
		roleMap.put("RENTER", EventParticipationReader.ENUM_ROLE_TENANT);
		roleMap.put("CONDUTTORE", EventParticipationReader.ENUM_ROLE_TENANT);
		roleMap.put("AFFITTUARIO", EventParticipationReader.ENUM_ROLE_TENANT);
		roleMap.put("TESTIMONE", EventParticipationReader.ENUM_ROLE_WITNESS);
		roleMap.put("GODPARENT", EventParticipationReader.ENUM_ROLE_SPONSOR);
		roleMap.put("GODFATHER", EventParticipationReader.ENUM_ROLE_SPONSOR);
		roleMap.put("GODMOTHER", EventParticipationReader.ENUM_ROLE_SPONSOR);
		roleMap.put("PADRINO", EventParticipationReader.ENUM_ROLE_SPONSOR);
		roleMap.put("MADRINA", EventParticipationReader.ENUM_ROLE_SPONSOR);
		roleMap.put("PRIEST", EventParticipationReader.ENUM_ROLE_OFFICIANT);
		roleMap.put("MINISTER", EventParticipationReader.ENUM_ROLE_OFFICIANT);
		roleMap.put("CELEBRANT", EventParticipationReader.ENUM_ROLE_OFFICIANT);
		roleMap.put("OFFICIANTE", EventParticipationReader.ENUM_ROLE_OFFICIANT);
		roleMap.put("CELEBRANTE", EventParticipationReader.ENUM_ROLE_OFFICIANT);
		roleMap.put("SACERDOTE", EventParticipationReader.ENUM_ROLE_OFFICIANT);
		roleMap.put("DICHIARANTE", EventParticipationReader.ENUM_ROLE_INFORMANT);
		roleMap.put("ATTORNEY", EventParticipationReader.ENUM_ROLE_POWER_OF_ATTORNEY);
		roleMap.put("PROXY", EventParticipationReader.ENUM_ROLE_POWER_OF_ATTORNEY);
		roleMap.put("PROCURATORE", EventParticipationReader.ENUM_ROLE_POWER_OF_ATTORNEY);
		roleMap.put("DEFENDANT", EventParticipationReader.ENUM_ROLE_ACCUSED);
		roleMap.put("IMPUTATO", EventParticipationReader.ENUM_ROLE_ACCUSED);
		roleMap.put("GIUDICE", EventParticipationReader.ENUM_ROLE_JUDGE);
		roleMap.put("SOLDATO", EventParticipationReader.ENUM_ROLE_SOLDIER);
		roleMap.put("ESECUTORE", EventParticipationReader.ENUM_ROLE_EXECUTOR);

		// ------------------------------
		// Privacy level
		// ------------------------------
		PRIVACY_LEVEL_MAP.put("PUBLIC", PrivacyReader.ENUM_LEVEL_PUBLIC);
		PRIVACY_LEVEL_MAP.put("RESTRICTED", PrivacyReader.ENUM_LEVEL_RESTRICTED);
		// RESN privacy: dati personali riservati
		PRIVACY_LEVEL_MAP.put("PRIVACY", PrivacyReader.ENUM_LEVEL_RESTRICTED);
		// RESN privacy: dati personali riservati
		PRIVACY_LEVEL_MAP.put("PRIVATE", PrivacyReader.ENUM_LEVEL_RESTRICTED);
		// RESN locked impedisce le modifiche, non la diffusione: non ha corrispondente in FLEF
		PRIVACY_LEVEL_MAP.put("CONFIDENTIAL", PrivacyReader.ENUM_LEVEL_CONFIDENTIAL); // RESN confidential (estensione standard GEDCOM)

		//the tables are public: nobody can change them
		EVENT_MAP = Map.copyOf(eventMap);
		ATTRIBUTE_MAP = Map.copyOf(attributeMap);
		ROLE_MAP = Map.copyOf(roleMap);
	}

	// ---- Metodi pubblici ----
	/** The standard event types that are acts between more parties, where the individual may have a role other than the principal. */
	private static final Set<String> MULTI_PARTY_EVENT_TYPES = Set.of(EventReader.ENUM_TYPE_MARRIAGE_CONTRACT, EventReader.ENUM_TYPE_MARRIAGE_LICENSE,
		EventReader.ENUM_TYPE_MARRIAGE_SETTLEMENT, EventReader.ENUM_TYPE_MARRIAGE_BANN, EventReader.ENUM_TYPE_MARRIAGE, EventReader.ENUM_TYPE_ENGAGEMENT, EventReader.ENUM_TYPE_DEED,
		EventReader.ENUM_TYPE_ESCROW, EventReader.ENUM_TYPE_CHANCERY, EventReader.ENUM_TYPE_WILL, EventReader.ENUM_TYPE_PROBATE, EventReader.ENUM_TYPE_GUARDIANSHIP,
		EventReader.ENUM_TYPE_PRISON, EventReader.ENUM_TYPE_PARDON, EventReader.ENUM_TYPE_JURY_DUTY, EventReader.ENUM_TYPE_BANKRUPTCY, EventReader.ENUM_TYPE_ADOPTION,
		EventReader.ENUM_TYPE_EMANCIPATION, EventReader.ENUM_TYPE_DIVORCE, EventReader.ENUM_TYPE_DIVORCE_FILED, EventReader.ENUM_TYPE_DIVORCE_DECREE,
		EventReader.ENUM_TYPE_ANNULMENT, EventReader.ENUM_TYPE_SEPARATION, EventReader.ENUM_TYPE_INTERNMENT, EventReader.ENUM_TYPE_LIBERATION,
		EventReader.ENUM_TYPE_DEPORTATION, EventReader.ENUM_TYPE_CORONER_REPORT);

	/** Whether the event is of a standard type about one individual (a relocation, a census...): the cited individual is its principal. */
	public static boolean isSingleSubjectEventType(final String type){
		return (type != null && FLEF_EVENT_TYPES.contains(type) && !MULTI_PARTY_EVENT_TYPES.contains(type));
	}

	/** Maps a GEDCOM event tag to the FLEF type of the event. */
	public static String mapEvent(String gedcomTag, String defaultValue){
		if(gedcomTag == null)
			return defaultValue;

		if(defaultValue != null && !defaultValue.isEmpty()){
			defaultValue = defaultValue.toLowerCase(Locale.ROOT);
		}
		else{
			defaultValue = "other";
		}
		return EVENT_MAP.getOrDefault(gedcomTag.toUpperCase(Locale.ROOT), defaultValue);
	}

	/**
	 * Maps a GEDCOM event to a FLEF event type.
	 * <p>
	 * The type of a generic event (EVEN) is given by its TYPE: a FLEF type (directly or through a synonym) if one matches, a
	 * custom type otherwise. A TYPE too long to be a type gives the generic type {@code event}.
	 *
	 * @param gedcomTag	The GEDCOM tag (e.g. {@code BIRT}, {@code EVEN}).
	 * @param gedcomType	The value of its TYPE, may be {@code null}.
	 * @return	The FLEF event type.
	 */
	public static String mapEventType(final String gedcomTag, final String gedcomType){
		//a custom tag (e.g. _MILT) gives a custom type, without the leading underscore
		if(Strings.CS.startsWith(gedcomTag, "_")){
			final String customToken = toTypeToken(gedcomTag);
			if(customToken != null)
				return EVENT_TYPE_SYNONYMS.getOrDefault(customToken, customToken);
		}
		if(!TAG_GENERIC_EVENT.equalsIgnoreCase(gedcomTag))
			return mapEvent(gedcomTag, gedcomTag);

		final String token = toTypeToken(gedcomType);
		if(token == null)
			return EVENT_MAP.get(TAG_GENERIC_EVENT);
		if(FLEF_EVENT_TYPES.contains(token))
			return token;
		return EVENT_TYPE_SYNONYMS.getOrDefault(token, token);
	}

	/**
	 * Converts a free-text GEDCOM type into a token valid as a FLEF custom type ({@code ([a-z][a-z0-9_]*:)?[a-z][a-z0-9_]*}).
	 *
	 * @param gedcomType	The type (e.g. {@code Military Service}).
	 * @return	The token (e.g. {@code military_service}), or {@code null} if the text is empty or is a description rather than
	 * 	a type.
	 */
	public static String toTypeToken(final String gedcomType){
		if(StringUtils.isBlank(gedcomType) || StringUtils.split(gedcomType).length > MAX_TYPE_WORDS)
			return null;

		final String ascii = PATTERN_DIACRITICS.matcher(Normalizer.normalize(gedcomType, Normalizer.Form.NFD))
			.replaceAll(StringUtils.EMPTY);
		final String token = StringUtils.strip(PATTERN_NON_TOKEN.matcher(ascii.toLowerCase(Locale.ROOT))
			.replaceAll("_"), "_");
		if(token.isEmpty())
			return null;

		//a custom value starts with a letter (`1940 census` -> `x_1940_census`)
		return (token.charAt(0) >= 'a' && token.charAt(0) <= 'z'? token: CUSTOM_TOKEN_DIGIT_PREFIX + token);
	}

	/**
	 * Maps a GEDCOM NAME_TYPE to a FLEF {@code PersonalNameStructure} type.
	 *
	 * @param gedcomNameType	The name type (aka, birth, immigrant, maiden, married, or user defined).
	 * @return	The FLEF type, or {@code null} if it cannot be expressed as a type.
	 */
	public static String mapNameType(final String gedcomNameType){
		final String token = toTypeToken(gedcomNameType);
		return ("aka".equals(token)? NameReader.ENUM_PERSONAL_TYPE_ALIAS: token);
	}

	/**
	 * Maps a GEDCOM PEDIGREE_LINKAGE_TYPE (FAMC.PEDI) to a FLEF relationship type.
	 * <p>
	 * A missing pedigree is taken as a birth one, as genealogical programs do.
	 *
	 * @param gedcomPedigree	The pedigree (adopted, birth, foster, sealing), may be {@code null}.
	 * @return	The FLEF relationship type.
	 */
	public static String mapPedigree(final String gedcomPedigree){
		if(StringUtils.isBlank(gedcomPedigree))
			return RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD;

		return switch(gedcomPedigree.trim().toUpperCase(Locale.ROOT)){
			case "ADOPTED" -> RelationshipReader.ENUM_TYPE_ADOPTIVE_CHILD;
			case "FOSTER" -> RelationshipReader.ENUM_TYPE_FOSTER_CHILD;
			//a sealing does not tell the nature of the relationship
			case "SEALING", "SEALED" -> RelationshipReader.ENUM_TYPE_CHILD;
			default -> RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD;
		};
	}

	/**
	 * Maps a GEDCOM CHILD_LINKAGE_STATUS (FAMC.STAT) to a FLEF confidence.
	 *
	 * @param gedcomStatus	The status (challenged, disproven, proven), may be {@code null}.
	 * @return	The FLEF confidence, or {@code null} if not determinable.
	 */
	public static String mapChildLinkageStatus(final String gedcomStatus){
		if(StringUtils.isBlank(gedcomStatus))
			return null;

		return switch(gedcomStatus.trim().toUpperCase(Locale.ROOT)){
			case "CHALLENGED", "DISPROVEN" -> ConfidenceReader.ENUM_LOW;
			case "PROVEN" -> ConfidenceReader.ENUM_HIGH;
			default -> null;
		};
	}

	/**
	 * Maps the ROLE of an individual associated with an event (GEDCOM 7) to a FLEF participation role.
	 *
	 * @param gedcomRole	The role (e.g. {@code WITN}, {@code GODP}, or the phrase of {@code OTHER}), may be {@code null}.
	 * @return	The FLEF role, or {@code null} if the role is not a function in the event (e.g. a kinship, as {@code FATH}).
	 */
	public static String mapEventRole(final String gedcomRole){
		if(StringUtils.isBlank(gedcomRole))
			return null;

		//"power of attorney" and "power-of-attorney" are the same role
		final String role = Strings.CS.replace(Strings.CS.replace(gedcomRole.trim().toUpperCase(Locale.ROOT), " ", "_"), "-", "_");
		return switch(role){
			case "WITN" -> EventParticipationReader.ENUM_ROLE_WITNESS;
			case "OFFICIATOR", "CLERGY" -> EventParticipationReader.ENUM_ROLE_OFFICIANT;
			case "GODP" -> EventParticipationReader.ENUM_ROLE_SPONSOR;
			// the principals of an event are linked by the event itself, not as associates
			case "CHILD", "PARENT", "SPOUSE" -> null;
			default -> ROLE_MAP.get(role);
		};
	}

	/**
	 * Tells whether the ROLE of a citation or of an association is a kinship (a father, a spouse...): it says how a person is related to
	 * another, which is recorded by their relationship, and the protocol never uses a participation role for it. Nothing is lost when
	 * it is not carried over.
	 *
	 * @param gedcomRole	The role, may be {@code null}.
	 */
	public static boolean isKinshipRole(final String gedcomRole){
		return (StringUtils.isNotBlank(gedcomRole)
			&& KINSHIP_ROLES.contains(Strings.CS.replace(Strings.CS.replace(gedcomRole.trim().toUpperCase(Locale.ROOT), " ", "_"), "-", "_")));
	}

	/**
	 * Returns the readable form of the ROLE of an associate (GEDCOM 7).
	 *
	 * @param gedcomRole	The role (e.g. {@code GODP}, or the phrase of {@code OTHER}), may be {@code null}.
	 * @return	The readable role (e.g. {@code Godparent}), the role itself if not an enumerated one, or {@code null} if blank.
	 */
	public static String mapAssociationRoleLabel(final String gedcomRole){
		if(StringUtils.isBlank(gedcomRole))
			return null;

		return switch(gedcomRole.trim().toUpperCase(Locale.ROOT)){
			case "CHIL" -> GedcomTexts.t("role.child");
			case "CLERGY" -> GedcomTexts.t("role.clergy");
			case "FATH" -> GedcomTexts.t("role.father");
			case "FRIEND" -> GedcomTexts.t("role.friend");
			case "GODP" -> GedcomTexts.t("role.godparent");
			case TAG_HUSBAND -> GedcomTexts.t("role.husband");
			case "MOTH" -> GedcomTexts.t("role.mother");
			case "MULTIPLE" -> GedcomTexts.t("role.multiple");
			case "NGHBR" -> GedcomTexts.t("role.neighbor");
			case "OFFICIATOR" -> GedcomTexts.t("role.officiator");
			case "PARENT" -> GedcomTexts.t("role.parent");
			case "SPOU" -> GedcomTexts.t("role.spouse");
			case TAG_WIFE -> GedcomTexts.t("role.wife");
			case "WITN" -> GedcomTexts.t("role.witness");
			case "OTHER" -> GedcomTexts.t("role.other");
			default -> gedcomRole.trim();
		};
	}

	/**
	 * Maps the language of a translated name (GEDCOM 7 TRAN.LANG, a BCP 47 tag) to the type of a FLEF transcription.
	 *
	 * @param language	The language (e.g. {@code en}, {@code ja-Latn}), may be {@code null}.
	 * @return	The type (e.g. {@code anglicized}, {@code romanized}), or {@code null} if not determinable.
	 */
	public static String mapTranslationType(final String language){
		if(StringUtils.isBlank(language))
			return null;

		final String[] subtags = StringUtils.split(language.trim(), "-_");
		// the script, when given, tells the writing system the name was converted to
		if(subtags.length > 1 && subtags[1].length() == 4){
			final String script = switch(subtags[1].toLowerCase(Locale.ROOT)){
				case "latn" -> TextValueVariantReader.ENUM_TRANSCRIPTION_TYPE_ROMANIZED;
				case "cyrl" -> TextValueVariantReader.ENUM_TRANSCRIPTION_TYPE_CYRILLIZED;
				case "arab" -> TextValueVariantReader.ENUM_TRANSCRIPTION_TYPE_ARABIZED;
				case "hebr" -> TextValueVariantReader.ENUM_TRANSCRIPTION_TYPE_HEBRAIZED;
				case "grek" -> TextValueVariantReader.ENUM_TRANSCRIPTION_TYPE_HELLENIZED;
				default -> null;
			};
			if(script != null)
				return script;
		}
		return switch(subtags[0].toLowerCase(Locale.ROOT)){
			case "en" -> TextValueVariantReader.ENUM_TRANSCRIPTION_TYPE_ANGLICIZED;
			case "fr" -> TextValueVariantReader.ENUM_TRANSCRIPTION_TYPE_FRANCIZED;
			case "de" -> TextValueVariantReader.ENUM_TRANSCRIPTION_TYPE_GERMANIZED;
			case "it" -> TextValueVariantReader.ENUM_TRANSCRIPTION_TYPE_ITALIANIZED;
			case "es" -> TextValueVariantReader.ENUM_TRANSCRIPTION_TYPE_HISPANICIZED;
			case "pt" -> TextValueVariantReader.ENUM_TRANSCRIPTION_TYPE_LUSITANIZED;
			case "la" -> TextValueVariantReader.ENUM_TRANSCRIPTION_TYPE_LATINIZED;
			default -> null;
		};
	}

	public static String mapAttribute(String gedcomTag, String defaultValue){
		if(gedcomTag == null)
			return defaultValue;

		if(defaultValue != null && !defaultValue.isEmpty()){
			defaultValue = defaultValue.toLowerCase(Locale.ROOT);
		}
		else{
			defaultValue = "other";
		}
		return ATTRIBUTE_MAP.getOrDefault(gedcomTag.toUpperCase(Locale.ROOT), defaultValue);
	}

	/**
	 * The literacy that an EDUC value states (some programs write "can write" / "cannot write" there: it is the literacy, not the
	 * education).
	 *
	 * @return	{@code literate} or {@code illiterate}, {@code null} if the value is not a statement of literacy.
	 */
	public static String mapLiteracy(final String educationValue){
		if(educationValue == null)
			return null;
		return LITERACY_MAP.get(StringUtils.normalizeSpace(educationValue).toLowerCase(Locale.ROOT));
	}

	public static String mapSex(String gedcomSex){
		if(gedcomSex == null){
			return IndividualReader.ENUM_SEX_UNKNOWN;
		}
		return SEX_MAP.getOrDefault(gedcomSex.toUpperCase(Locale.ROOT), IndividualReader.ENUM_SEX_UNKNOWN);
	}

	/**
	 * Maps the type a program wrote for a source (e.g. {@code _TYPE Census Record}) to a {@code SourceRecord.kind}.
	 * <p>
	 * A type that is not one of the vocabulary nor a known synonym is kept as it was written (as a token, the original information
	 * is not lost).
	 * </p>
	 *
	 * @param sourceType	The type, may be {@code null}.
	 * @return	The kind, or {@code null} if the text is empty or is a description rather than a type.
	 */
	public static String mapSourceKind(final String sourceType){
		final String token = toTypeToken(sourceType);
		return (token != null? SOURCE_KIND_MAP.getOrDefault(token, token): null);
	}

	/**
	 * @param text	A text (a medium, a tag, ...), may be {@code null}.
	 * @return	The kind of the vocabulary the text says, or {@code null} if it does not say a known one (a custom kind is never made
	 * 	from it).
	 */
	public static String mapKnownSourceKind(final String text){
		final String token = toTypeToken(text);
		return (token != null? SOURCE_KIND_MAP.get(token): null);
	}

	/**
	 * The kind of the source that a TYPE of an event (e.g. {@code BIRT.TYPE religious}) tells: a civil or religious event is
	 * recorded in a civil registration or in a church register.
	 *
	 * @param eventType	The TYPE of the event, may be {@code null}.
	 * @return	{@code civil_registration} or {@code church_register}, {@code null} if the TYPE says neither.
	 */
	public static String mapEventTypeSourceKind(final String eventType){
		final String kind = mapKnownSourceKind(eventType);
		return (SourceReader.ENUM_KIND_CIVIL_REGISTRATION.equals(kind) || SourceReader.ENUM_KIND_CHURCH_REGISTER.equals(kind)? kind: null);
	}

	public static String mapMediaType(String gedcomMedia){
		if(gedcomMedia == null){
			return null;
		}
		return MEDIA_TYPE_MAP.getOrDefault(gedcomMedia.toUpperCase(Locale.ROOT), gedcomMedia.toLowerCase(Locale.ROOT));
	}

	/**
	 * Determines the kind of a FLEF MediaRecord.
	 *
	 * @param gedcomMediaType	The SOURCE_MEDIA_TYPE (FORM.TYPE or FORM.MEDI, e.g. {@code photo}), may be {@code null}.
	 * @param gedcomFormat	The MULTIMEDIA_FORMAT (FORM, e.g. {@code jpg}, or a media type as {@code image/jpeg}), may be
	 * 	{@code null}.
	 * @param uri	The file, may be {@code null}.
	 * @return	The kind ({@code image}, {@code document}, {@code audio}, {@code video}).
	 */
	public static String mapMediaKind(final String gedcomMediaType, final String gedcomFormat, final String uri){
		if(gedcomMediaType != null)
			switch(gedcomMediaType.trim().toLowerCase(Locale.ROOT)){
				case SourceReader.ENUM_MEDIA_TYPE_PHOTO -> {
					return MediaReader.ENUM_KIND_IMAGE;
				}
				case SourceReader.ENUM_MEDIA_TYPE_AUDIO -> {
					return MediaReader.ENUM_KIND_AUDIO;
				}
				case SourceReader.ENUM_MEDIA_TYPE_VIDEO -> {
					return MediaReader.ENUM_KIND_VIDEO;
				}
				default -> {}
			}

		if(StringUtils.isNotBlank(gedcomFormat)){
			final String format = gedcomFormat.trim()
				.toLowerCase(Locale.ROOT);
			if(format.startsWith("image/"))
				return MediaReader.ENUM_KIND_IMAGE;
			if(format.startsWith("audio/"))
				return MediaReader.ENUM_KIND_AUDIO;
			if(format.startsWith("video/"))
				return MediaReader.ENUM_KIND_VIDEO;
			if(!format.contains("/"))
				return MediaReader.inferKind("file." + format);
		}
		return MediaReader.inferKind(uri);
	}

	/**
	 * Maps GEDCOM RESN (restriction notice) tag values to FLEF privacy levels.
	 *
	 * @param gedcomLevel the raw value of the RESN tag (e.g., "locked", "privacy")
	 * @return the mapped FLEF privacy level string ("restricted" or "confidential"), or {@code null} if the restriction does
	 * 	not limit the diffusion of the data (e.g. "locked")
	 */
	public static String mapPrivacyLevel(String gedcomLevel){
		if(StringUtils.isEmpty(gedcomLevel)){
			return null;
		}

		// several values separated by a space or a comma (e.g. "privacy, locked"): the most restrictive one wins
		String level = null;
		for(final String value : StringUtils.split(gedcomLevel.trim().toUpperCase(Locale.ROOT), ", ")){
			final String mapped = PRIVACY_LEVEL_MAP.get(value);
			if(mapped != null && (level == null || PrivacyReader.ENUM_LEVEL_CONFIDENTIAL.equals(mapped)))
				level = mapped;
		}
		return level;
	}

	private GEDCOMMapper(){
	}

}
