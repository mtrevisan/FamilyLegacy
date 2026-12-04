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

import io.github.mtrevisan.familylegacy.consanguinity.KinshipCalculator;
import io.github.mtrevisan.familylegacy.consanguinity.KinshipVocabulary;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.RecordDisplay;
import io.github.mtrevisan.familylegacy.io.model.readers.ConclusionReader;
import io.github.mtrevisan.familylegacy.io.model.readers.CulturalNormReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.GroupReader;
import io.github.mtrevisan.familylegacy.io.model.readers.HistoricEventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IdentityHypothesisReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.MediaReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RepositoryCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RepositoryReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ResearchActivityReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ResearchQuestionReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ResearchTaskReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.places.PlaceAttestation;
import io.github.mtrevisan.familylegacy.privacy.LivingPrivacy;
import io.github.mtrevisan.familylegacy.privacy.PrivacyPolicy;
import io.github.mtrevisan.familylegacy.privacy.PrivacyResolver;
import io.github.mtrevisan.familylegacy.reports.i18n.ReportLabels;
import io.github.mtrevisan.familylegacy.reports.index.RelationIndex;
import io.github.mtrevisan.familylegacy.reports.index.ReportFormatters;
import io.github.mtrevisan.familylegacy.sources.SourceDerivationTree;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;


/**
 * Immutable shared state for a single report generation process.
 * Holds references to the underlying model, root entity, report configuration,
 * specialized indices, and internationalization label providers.
 */
public final class ReportContext{

	private static final String TAG_TITLE = SourceReader.TAG_TITLE;
	private static final String TAG_TYPE = HistoricEventReader.TAG_TYPE;


	/** Categorizes the type of the root FLEF record being reported. */
	public enum RootKind{
		INDIVIDUAL(IndividualReader.TYPE),
		GROUP(GroupReader.TYPE),
		EVENT(EventReader.TYPE),
		SOURCE(SourceReader.TYPE),
		PLACE(PlaceReader.TYPE),
		REPOSITORY(RepositoryReader.TYPE),
		DOCUMENT(MediaReader.TYPE),
		RESEARCH_QUESTION(ResearchQuestionReader.TYPE),
		RESEARCH_ACTIVITY(ResearchActivityReader.TYPE),
		RESEARCH_TASK(ResearchTaskReader.TYPE),
		CONCLUSION(ConclusionReader.TYPE),
		IDENTITY_HYPOTHESIS(IdentityHypothesisReader.TYPE),
		CULTURAL_NORM(CulturalNormReader.TYPE),
		HISTORIC_EVENT(HistoricEventReader.TYPE),
		/** Any other record: only the common sections. */
		OTHER(null);


		private static final Map<String, RootKind> BY_TAG = new HashMap<>();
		static{
			for(final RootKind kind : values())
				if(kind.tag != null)
					BY_TAG.put(kind.tag, kind);
		}


		private final String tag;


		/** @param tag	The tag of the records of this kind, {@code null} if it is the kind of all the others. */
		RootKind(final String tag){
			this.tag = tag;
		}

		/** @return	The kind of a record with the tag (any case), {@link #OTHER} if there is none. */
		static RootKind ofTag(final String tag){
			return (tag != null? BY_TAG.getOrDefault(tag.toUpperCase(Locale.ROOT), OTHER): OTHER);
		}
	}


	final FLEFModel model;
	final FLEFRecord root;
	final ReportConfig config;
	final ReportLabels labels;
	final RelationIndex index;

	private final RootKind rootKind;
	/** The records the sections that collect (sources, media, places) read from: the root, or the persons of a multi-person report. */
	private final List<FLEFRecord> subjects;
	/** Who owns each source citation: found once for the contexts of a report, that share it. */
	private final SharedLookups shared;
	//lazily initialised, safe for concurrent use: volatile, published fully built (a race only builds a value twice)
	private volatile Set<String> relatedRecordIds;

	private volatile KinshipCalculator kinship;
	private volatile KinshipCalculator legalKinship;
	private volatile CitationRenderer citations;
	private volatile PlaceAttestation placeAttestation;
	private volatile Function<String, String> contextLabelResolver;


	/**
	 * Factory method to construct an immutable {@link ReportContext}.
	 *
	 * @param model  The domain model containing FLEF records.
	 * @param root   The root record to generate the report for.
	 * @param config The report configuration options.
	 * @return A fully initialized report context.
	 */
	public static ReportContext build(final FLEFModel model, final FLEFRecord root, final ReportConfig config){
		Objects.requireNonNull(model, "model");
		Objects.requireNonNull(root, "root");
		Objects.requireNonNull(config, "config");

		return new ReportContext(model, root, config, null, List.of(root));
	}

	/**
	 * Builds a context that reuses a pre-built {@link RelationIndex}. Use this
	 * overload when generating reports for many persons of the same model, so
	 * the index is built once and shared.
	 */
	static ReportContext build(final FLEFModel model, final FLEFRecord root, final ReportConfig config,
			final RelationIndex sharedIndex){
		return new ReportContext(model, root, config, sharedIndex, List.of(root));
	}

	/**
	 * Builds a context for the sections that gather what is cited by several persons at once (the sources, media and places of an
	 * ancestor or descendant report).
	 *
	 * @param subjects	The persons whose records are collected; the first one is the root.
	 */
	static ReportContext buildForSubjects(final FLEFModel model, final ReportConfig config, final RelationIndex sharedIndex,
			final List<FLEFRecord> subjects){
		return new ReportContext(model, subjects.getFirst(), config, sharedIndex, List.copyOf(subjects));
	}


	private ReportContext(final FLEFModel model, final FLEFRecord root, final ReportConfig config,
			final RelationIndex sharedIndex, final List<FLEFRecord> subjects){
		this(model, root, config, sharedIndex, subjects, new SharedLookups());
	}

	private ReportContext(final FLEFModel model, final FLEFRecord root, final ReportConfig config,
			final RelationIndex sharedIndex, final List<FLEFRecord> subjects, final SharedLookups shared){
		this.shared = shared;
		this.subjects = subjects;
		this.model = model;
		this.root = root;
		this.config = config;
		this.labels = new ReportLabels(config.language(), config.dateFormat());
		this.index = (sharedIndex != null? sharedIndex: RelationIndex.build(model, this::isVisible));
		this.rootKind = detectRootKind(root);
	}

	/**
	 * @param newRoot	Another record of the same model.
	 * @return	A context of the same report (same options and index) about another record: it is how a report that has a section for each
	 * 	record (the Full Bibliography) builds them.
	 */
	ReportContext withRoot(final FLEFRecord newRoot){
		return new ReportContext(model, newRoot, config, index, List.of(newRoot), shared);
	}

	/**
	 * @param citation	A source citation of the model.
	 * @return	The record that holds the citation, or {@code null}.
	 */
	FLEFRecord ownerOfCitation(final FLEFRecord citation){
		return shared.of(model).get(citation);
	}

	/**
	 * What is found once for the contexts of a report, built when first needed: the record that holds each source citation of a model (a
	 * citation is an embedded structure, found by identity) and the derivations of its sources.
	 */
	private static final class SharedLookups{

		private Map<FLEFRecord, FLEFRecord> owners;
		private SourceDerivationTree derivations;
		private PrivacyResolver privacy;
		private KinshipCalculator kinship;
		private KinshipCalculator legalKinship;
		private Map<String, List<FLEFRecord>> relationshipsBySubject;
		private Map<String, List<FLEFRecord>> participationsByEvent;
		/** What the report adds to the persons it mentions (their number, the bold of the direct ancestors): set once by the generator. */
		private volatile PersonMarks marks = PersonMarks.NONE;


		/** The kinship calculators are kept with what they computed: the contexts of a report ask the same ones again and again. */
		synchronized KinshipCalculator kinshipOf(final FLEFModel model, final KinshipVocabulary vocabulary){
			if(kinship == null)
				kinship = KinshipCalculator.forModel(model).withVocabulary(vocabulary);
			return kinship;
		}

		synchronized KinshipCalculator legalKinshipOf(final FLEFModel model, final KinshipVocabulary vocabulary){
			if(legalKinship == null)
				legalKinship = KinshipCalculator.forModelWithLegalParents(model).withVocabulary(vocabulary);
			return legalKinship;
		}

		/** @return	The records that the context shows, of a type, by the key (found once, in the order of the model). */
		private static Map<String, List<FLEFRecord>> groupedBy(final ReportContext context, final String type, final Function<FLEFRecord, String> key){
			final Map<String, List<FLEFRecord>> result = new HashMap<>();
			for(final FLEFRecord record : context.visibleRecordsByType(type)){
				final String id = key.apply(record);
				if(id != null)
					result.computeIfAbsent(id, k -> new ArrayList<>(2))
						.add(record);
			}
			return result;
		}

		synchronized List<FLEFRecord> relationshipsOf(final ReportContext context, final String subjectId){
			if(relationshipsBySubject == null)
				relationshipsBySubject = groupedBy(context, RelationshipReader.TYPE,
					relationship -> relationship.extractReferencedId(RelationshipReader.TAG_SUBJECT, IndividualReader.TYPE));
			return relationshipsBySubject.getOrDefault(subjectId, List.of());
		}

		synchronized List<FLEFRecord> participationsOf(final ReportContext context, final String eventId){
			if(participationsByEvent == null)
				participationsByEvent = groupedBy(context, EventParticipationReader.TYPE,
					participation -> FLEFRecordHelper.getChildValue(participation, EventParticipationReader.TAG_EVENT));
			return participationsByEvent.getOrDefault(eventId, List.of());
		}


		synchronized PrivacyResolver privacyOf(final FLEFModel model){
			if(privacy == null)
				privacy = new PrivacyResolver(model);
			return privacy;
		}


		synchronized SourceDerivationTree derivationsOf(final FLEFModel model, final Predicate<FLEFRecord> visible){
			if(derivations == null)
				derivations = new SourceDerivationTree(model.getRecordsByType(SourceReader.TYPE).stream()
					.filter(visible)
					.toList());
			return derivations;
		}


		synchronized Map<FLEFRecord, FLEFRecord> of(final FLEFModel model){
			if(owners == null){
				owners = new IdentityHashMap<>();
				for(final FLEFRecord rec : model.getRecords())
					//the citations of the parts of a record (a name, a note, a place, ...) belong to the record
					for(final FLEFRecord citation : ReportFormatters.collectDescendantsWithTag(rec, SourceCitationReader.TAG_SOURCE))
						owners.putIfAbsent(citation, rec);
			}
			return owners;
		}

	}

	/** @return	The records that the sections collecting sources, media and places read from: the root, unless it is a multi-person report. */
	public List<FLEFRecord> subjects(){
		return subjects;
	}

	/** @return	What kind of record a report about the given one is. */
	public static RootKind rootKindOf(final FLEFRecord root){
		return detectRootKind(root);
	}


	private static RootKind detectRootKind(final FLEFRecord root){
		return RootKind.ofTag(root.getTag());
	}

	public RootKind rootKind(){
		return rootKind;
	}

	public boolean isGroupRoot(){
		return (rootKind == RootKind.GROUP);
	}

	public boolean isEventRoot(){
		return (rootKind == RootKind.EVENT);
	}

	public boolean isSourceRoot(){
		return (rootKind == RootKind.SOURCE);
	}

	public boolean isPlaceRoot(){
		return (rootKind == RootKind.PLACE);
	}

	public boolean isRepositoryRoot(){
		return (rootKind == RootKind.REPOSITORY);
	}

	public boolean isDocumentRoot(){
		return rootKind == RootKind.DOCUMENT;
	}

	public boolean isResearchQuestionRoot(){
		return rootKind == RootKind.RESEARCH_QUESTION;
	}

	public boolean isConclusionRoot(){
		return rootKind == RootKind.CONCLUSION;
	}

	public boolean isResearchActivityRoot(){
		return rootKind == RootKind.RESEARCH_ACTIVITY;
	}

	public boolean isResearchTaskRoot(){
		return rootKind == RootKind.RESEARCH_TASK;
	}

	public boolean isIdentityHypothesisRoot(){
		return rootKind == RootKind.IDENTITY_HYPOTHESIS;
	}

	public boolean isCulturalNormRoot(){
		return rootKind == RootKind.CULTURAL_NORM;
	}

	public boolean isHistoricEventRoot(){
		return rootKind == RootKind.HISTORIC_EVENT;
	}


	/** @return	Whether the notes of the records are written: the ordinary ones, or the stories (that are chosen apart). */
	public boolean writesNotes(){
		return (config.notes() || config.stories() != StoryPlacement.EXCLUDE);
	}


	/* ======================================================================
	 *                          Privacy
	 * ====================================================================== */

	/**
	 * Three-level privacy decision, applied uniformly to every record,
	 * including embedded nodes such as {@code source} citations that carry
	 * their own {@code privacy} block.
	 *
	 * <ul>
	 *   <li>{@link PrivacyPolicy#SHOW_ALL}: every node is visible;</li>
	 *   <li>{@link PrivacyPolicy#HIDE_CONFIDENTIAL}: {@code confidential}
	 *       nodes are hidden, {@code restricted} and {@code public} are shown;</li>
	 *   <li>{@link PrivacyPolicy#HIDE_RESTRICTED_AND_CONFIDENTIAL}: both
	 *       {@code confidential} and {@code restricted} are hidden.</li>
	 * </ul>
	 */
	public boolean isVisible(final FLEFRecord record){
		if(record == null)
			return false;

		final PrivacyPolicy policy = config.privacyPolicy();
		if(policy == PrivacyPolicy.SHOW_ALL)
			return true;

		//the level is the effective one: declared (unless expired), inherited, living person, national id
		final PrivacyResolver.Effective effective = privacy().describe(record);
		if(policy.hides(effective.level()))
			return false;

		//what concerns an individual that may be living: all of it is hidden, or all but the name and the role in the family
		if(concealsLiving() && privacy().concernsLiving(record))
			return (config.livingPrivacy() == LivingPrivacy.NAME_AND_ROLE
				&& (IndividualReader.isOfType(record) || RelationshipReader.isOfType(record)));
		return true;
	}

	/** @return	Whether the report hides something about the individuals that may be living. */
	private boolean concealsLiving(){
		return (config.privacyPolicy() != PrivacyPolicy.SHOW_ALL && config.livingPrivacy() != LivingPrivacy.SHOW);
	}

	/**
	 * Whether the record is shown with its name and its role only, because it is about an individual that may be living (or a
	 * relationship of such an individual) and the report shows nothing more about them: the notes, the citations, the picture and the
	 * rest of the record are left out.
	 *
	 * @param record	A record.
	 * @return	Whether only the name and the role of the record are shown.
	 */
	public boolean isRedacted(final FLEFRecord record){
		return (record != null && config.livingPrivacy() == LivingPrivacy.NAME_AND_ROLE && concealsLiving()
			&& privacy().concernsLiving(record));
	}

	/** The resolver is shared by the contexts of a report: indexing the model for it is done once, not for each person. */
	private PrivacyResolver privacy(){
		return shared.privacyOf(model);
	}

	public FLEFRecord visible(final FLEFRecord rec){
		return (isVisible(rec)? rec: null);
	}

	public List<FLEFRecord> visible(final List<FLEFRecord> recs){
		if(recs == null || recs.isEmpty())
			return List.of();
		if(config.privacyPolicy() == PrivacyPolicy.SHOW_ALL)
			return recs;
		return recs.stream().filter(this::isVisible).toList();
	}

	public List<FLEFRecord> visibleRecordsByType(final String type){
		return visible(model.getRecordsByType(type));
	}

	/** @return	The visible relationships whose subject is the individual, in the order of the model (found once for the contexts of a report). */
	public List<FLEFRecord> visibleRelationshipsOf(final String subjectId){
		return (subjectId != null? shared.relationshipsOf(this, subjectId): List.of());
	}

	/** @return	The visible participations in the event, in the order of the model (found once for the contexts of a report). */
	public List<FLEFRecord> visibleParticipationsOf(final String eventId){
		return (eventId != null? shared.participationsOf(this, eventId): List.of());
	}

	public List<FLEFRecord> visibleChildren(final FLEFRecord parent, final String tag){
		//a record shown with its name and its role only has no notes, citations, ...
		if(!IndividualReader.TAG_NAME.equalsIgnoreCase(tag) && isRedacted(parent))
			return List.of();
		return visible(FLEFRecordHelper.findChildren(parent, tag));
	}


	/* ======================================================================
	 *                          Related records
	 * ====================================================================== */

	public Set<String> relatedRecordIds(){
		Set<String> result = relatedRecordIds;
		if(result == null){
			result = Collections.unmodifiableSet(computeRelatedRecordIds());
			relatedRecordIds = result;
		}
		return result;
	}

	private Set<String> computeRelatedRecordIds(){
		final Set<String> ids = new LinkedHashSet<>();
		ids.add(root.getId());

		switch(rootKind){
			case INDIVIDUAL -> computeForIndividual(ids);
			case GROUP -> computeForGroup(ids);
			case EVENT -> computeForEvent(ids);
			case SOURCE -> computeForSource(ids);
			case PLACE -> computeForPlace(ids);
			case REPOSITORY -> computeForRepository(ids);
			case DOCUMENT -> computeForDocument(ids);
			case RESEARCH_QUESTION -> computeForResearchQuestion(ids);
			case CONCLUSION -> computeForConclusion(ids);
			case RESEARCH_ACTIVITY -> computeForResearchActivity(ids);
			case RESEARCH_TASK -> computeForResearchTask(ids);
			case IDENTITY_HYPOTHESIS -> computeForIdentityHypothesis(ids);
			case CULTURAL_NORM -> computeForPlaceAndSources(ids, CulturalNormReader.TAG_PLACE, CulturalNormReader.TAG_SOURCE);
			case HISTORIC_EVENT -> computeForPlaceAndSources(ids, HistoricEventReader.TAG_PLACE, HistoricEventReader.TAG_SOURCE);
			case OTHER -> { /* only the root itself */ }
		}
		return ids;
	}

	private void computeForIndividual(final Set<String> ids){
		for(final FLEFRecord e : index.eventsOf(root)) ids.add(e.getId());
		for(final FLEFRecord a : index.attributesOf(root)) ids.add(a.getId());
		for(final FLEFRecord r : index.relationshipsOfSubject(root)) ids.add(r.getId());
		for(final FLEFRecord ep : index.participationsOfParticipant(root)) ids.add(ep.getId());
		for(final FLEFRecord m : index.groupMembershipsOf(root)) ids.add(m.getId());
		addIdentityHypotheses(ids);
	}

	private void computeForGroup(final Set<String> ids){
		for(final FLEFRecord a : index.attributesOfGroup(root)) ids.add(a.getId());
		for(final FLEFRecord e : index.eventsOfGroup(root)) ids.add(e.getId());
		for(final FLEFRecord m : index.membersOf(root)) ids.add(m.getId());
		for(final FLEFRecord r : index.parentGroupsOf(root)) ids.add(r.getId());
		for(final FLEFRecord r : index.childGroupsOf(root)) ids.add(r.getId());
		for(final FLEFRecord ep : index.participationsOfParticipant(root)) ids.add(ep.getId());
		addIdentityHypotheses(ids);
	}

	private void computeForEvent(final Set<String> ids){
		for(final FLEFRecord ep : index.participationsOfEvent(root)) ids.add(ep.getId());
	}

	private void computeForSource(final Set<String> ids){
		for(final FLEFRecord c : index.citationsOfSource(root))
			if(c.getId() != null) ids.add(c.getId());
		for(final FLEFRecord d : index.documentsOfSource(root))
			if(d.getId() != null) ids.add(d.getId());
		for(final FLEFRecord r : index.repositoriesOfSource(root))
			if(r.getId() != null) ids.add(r.getId());
	}

	private void computeForPlace(final Set<String> ids){
		for(final FLEFRecord e : index.eventsAtPlace(root)) ids.add(e.getId());
		for(final FLEFRecord e : index.eventsByPlace(root)) ids.add(e.getId());
		for(final FLEFRecord a : index.attributesAtPlace(root)) ids.add(a.getId());
		for(final FLEFRecord r : index.placeRelationshipsAsSubject(root)) ids.add(r.getId());
		for(final FLEFRecord r : index.placeRelationshipsAsTarget(root)) ids.add(r.getId());
		addIdentityHypotheses(ids);
	}

	private void computeForRepository(final Set<String> ids){
		for(final FLEFRecord s : index.sourcesOfRepository(root)) ids.add(s.getId());
		for(final FLEFRecord rc : index.repositoryCitationsOf(root))
			if(rc.getId() != null) ids.add(rc.getId());
	}

	private void computeForDocument(final Set<String> ids){
		for(final FLEFRecord src : index.sourcesOfDocument(root))
			ids.add(src.getId());
		for(final FLEFRecord cit : index.citationsOfDocument(root))
			if(cit.getId() != null) ids.add(cit.getId());
	}

	private void computeForResearchQuestion(final Set<String> ids){
		for(final FLEFRecord a : index.activitiesForQuestion(root)) ids.add(a.getId());
		for(final FLEFRecord t : index.tasksForQuestion(root)) ids.add(t.getId());
		for(final FLEFRecord c : index.conclusionsForQuestion(root)) ids.add(c.getId());
		for(final FLEFRecord target : FLEFRecordHelper.findChildren(root, ResearchQuestionReader.TAG_TARGET)){
			final FLEFRecord ref = target.getTheOnlyChild();
			if(ref != null && ref.getValue() != null && !ref.getValue().isBlank())
				ids.add(ref.getValue());
		}
	}

	private void computeForConclusion(final Set<String> ids){
		for(final FLEFRecord r : FLEFRecordHelper.findChildren(root, ConclusionReader.TAG_RESOLVES)){
			final FLEFRecord ref = r.getTheOnlyChild();
			if(ref != null && ref.getValue() != null && !ref.getValue().isBlank())
				ids.add(ref.getValue());
		}
		final FLEFRecord preferred = FLEFRecordHelper.findChild(root, ConclusionReader.TAG_PREFERRED);
		if(preferred != null){
			final FLEFRecord ref = preferred.getTheOnlyChild();
			if(ref != null && ref.getValue() != null && !ref.getValue().isBlank())
				ids.add(ref.getValue());
		}
		for(final FLEFRecord q : FLEFRecordHelper.findChildren(root, ConclusionReader.TAG_RESEARCH))
			if(q.getValue() != null) ids.add(q.getValue());
	}

	private void computeForResearchActivity(final Set<String> ids){
		addValuesOf(ids, ResearchActivityReader.TAG_QUESTION);
		addValuesOf(ids, ResearchActivityReader.TAG_PARENT_ACTIVITY);
		addValuesOf(ids, ResearchActivityReader.TAG_FOLLOW_UP);
		for(final FLEFRecord t : index.tasksForActivity(root))
			ids.add(t.getId());
		for(final FLEFRecord target : FLEFRecordHelper.findChildren(root, ResearchActivityReader.TAG_TARGET))
			addValue(ids, target.getTheOnlyChild());
		addSourcesWithRepositories(ids, ResearchActivityReader.TAG_SOURCE);
	}

	private void computeForResearchTask(final Set<String> ids){
		addValuesOf(ids, ResearchTaskReader.TAG_QUESTION);
		final String createdBy = FLEFRecordHelper.getChildValue(root, ResearchTaskReader.TAG_CREATED_BY);
		if(StringUtils.isNotBlank(createdBy))
			ids.add(createdBy);
	}

	private void computeForIdentityHypothesis(final Set<String> ids){
		for(final FLEFRecord cand : FLEFRecordHelper.findChildren(root, IdentityHypothesisReader.TAG_IDENTITY))
			addValue(ids, cand.getTheOnlyChild());
		addSourcesWithRepositories(ids, IdentityHypothesisReader.TAG_SOURCE);
	}

	private void computeForPlaceAndSources(final Set<String> ids, final String tagPlace, final String tagSource){
		final String placeId = FLEFRecordHelper.getChildValue(root, FLEFRecordHelper.composePath(tagPlace, PlaceCitationReader.TAG_PLACE));
		if(StringUtils.isNotBlank(placeId))
			ids.add(placeId);
		addSourcesWithRepositories(ids, tagSource);
	}

	/** Adds the sources cited by the root (the citations are the children with the given tag) and the repositories that hold them. */
	private void addSourcesWithRepositories(final Set<String> ids, final String tagSource){
		for(final FLEFRecord citation : FLEFRecordHelper.findChildren(root, tagSource)){
			final String sourceId = SourceCitationReader.extractSource(citation);
			if(StringUtils.isBlank(sourceId))
				continue;

			ids.add(sourceId);
			final FLEFRecord source = model.getRecordById(sourceId);
			if(source != null)
				for(final FLEFRecord repositoryCitation : index.repositoriesOfSource(source)){
					final String repositoryId = RepositoryCitationReader.extractRepository(repositoryCitation);
					if(StringUtils.isNotBlank(repositoryId))
						ids.add(repositoryId);
				}
		}
	}

	/** Adds the values of the children of the root with the given tag (references to other records). */
	private void addValuesOf(final Set<String> ids, final String tag){
		for(final FLEFRecord ref : FLEFRecordHelper.findChildren(root, tag))
			addValue(ids, ref);
	}

	private static void addValue(final Set<String> ids, final FLEFRecord ref){
		if(ref != null && StringUtils.isNotBlank(ref.getValue()))
			ids.add(ref.getValue());
	}

	private void addIdentityHypotheses(final Set<String> ids){
		for(final FLEFRecord h : visibleRecordsByType(IdentityHypothesisReader.TYPE)){
			for(final FLEFRecord cand : FLEFRecordHelper.findChildren(h, IdentityHypothesisReader.TAG_IDENTITY)){
				final FLEFRecord ref = cand.getTheOnlyChild();
				if(ref != null && Objects.equals(root.getId(), ref.getValue()))
					ids.add(h.getId());
			}
		}
	}


	/* ======================================================================
	 *                          Shared resources
	 * ====================================================================== */

	public KinshipCalculator kinship(){
		KinshipCalculator result = kinship;
		if(result == null){
			result = shared.kinshipOf(model, labels.kinship());
			kinship = result;
		}
		return result;
	}

	/** @return	The kinship that counts the adoptive, foster and other legal links too, not only the blood ones. */
	public KinshipCalculator legalKinship(){
		KinshipCalculator result = legalKinship;
		if(result == null){
			result = shared.legalKinshipOf(model, labels.kinship());
			legalKinship = result;
		}
		return result;
	}

	/** @return	The interval in which each place surely existed, from the sources the report shows. */
	public PlaceAttestation placeAttestation(){
		PlaceAttestation result = placeAttestation;
		if(result == null){
			result = new PlaceAttestation(model, this::isVisible);
			placeAttestation = result;
		}
		return result;
	}

	/**
	 * @param placeId	The id of a place.
	 * @return	The interval in which the place surely existed, formatted as a text ("1750 – 1900"), or {@code null} if it is not known.
	 */
	String placeAttestationText(final String placeId){
		final PlaceAttestation.Interval interval = placeAttestation().of(placeId);
		if(interval == null)
			return null;

		final Function<String, String> normResolver = contextLabelResolver();
		final String from = GenealogicalDateHelper.formatDateStructure(interval.holder(), PlaceAttestation.Interval.TAG_FROM, labels, normResolver);
		if(interval.sameDate() || from == null)
			return from;

		final String to = GenealogicalDateHelper.formatDateStructure(interval.holder(), PlaceAttestation.Interval.TAG_TO, labels, normResolver);
		return (to != null? from + " – " + to: from);
	}

	/** @return	The derivations of the sources the report shows. */
	public SourceDerivationTree derivations(){
		return shared.derivationsOf(model, this::isVisible);
	}

	public CitationRenderer citations(){
		CitationRenderer result = citations;
		if(result == null){
			result = new CitationRenderer(this);
			citations = result;
		}
		return result;
	}

	public Function<String, String> contextLabelResolver(){
		Function<String, String> result = contextLabelResolver;
		if(result == null){
			result = this::resolveContextLabel;
			contextLabelResolver = result;
		}
		return result;
	}

	public String resolveContextLabel(final String id){
		if(id == null)
			return null;

		final FLEFRecord rec = model.getRecordById(id);
		if(rec == null)
			return id;

		final String title = FLEFRecordHelper.getChildValue(rec, TAG_TITLE);
		if(title != null && !title.isBlank())
			return title.trim();

		if(CulturalNormReader.isOfType(rec)){
			final String rt = FLEFRecordHelper.getChildValue(rec, CulturalNormReader.TAG_TYPE);
			if(rt != null && !rt.isBlank())
				return labels.enumValue("enum.cultural_norm.rule_type", rt);
		}
		else{
			final String t = FLEFRecordHelper.getChildValue(rec, TAG_TYPE);
			if(t != null && !t.isBlank())
				return labels.enumValue("enum.historic_event.type", t);
		}
		return id;
	}


	/* ======================================================================
	 *                          Lookups
	 * ====================================================================== */

	/**
	 * Sets what the report adds to the persons it mentions; it is shared by the contexts of the same report (the ones of its persons).
	 *
	 * @param marks	The numbers of the persons and the direct ancestors.
	 */
	void useMarks(final PersonMarks marks){
		shared.marks = Objects.requireNonNull(marks);
	}

	/** @return	Whether the person is a direct ancestor of the subject of the report, and the report writes them in bold. */
	boolean isDirectAncestor(final FLEFRecord person){
		return shared.marks.isDirectAncestor(person);
	}

	/** @return	The number the person has in the numbering of the report, {@code null} if the report does not number it. */
	String numberOf(final FLEFRecord person){
		return shared.marks.numberOf(person);
	}

	/**
	 * @param person	A person.
	 * @param escape	Whether the name is escaped for the text of the report.
	 * @return	The name of the person as another person of the report mentions it: in bold if it is a direct ancestor (and the report is asked
	 * 	to), followed by its number in brackets if the cross references are on and the person has one.
	 */
	String mention(final FLEFRecord person, final boolean escape){
		final String name = (escape? ReportFormatters.escape(narrativeName(person)): narrativeName(person));
		return decorated(person, name);
	}

	/** @return	The text that identifies the person (with the identifier) as {@link #displayText(FLEFRecord)}, decorated as a mention is. */
	String mentionDisplay(final FLEFRecord person){
		return decorated(person, ReportFormatters.escape(displayText(person)));
	}

	/** @return	The text that identifies the person (with the identifier), in bold if it is a direct ancestor, as a list of the persons writes it. */
	String listedDisplay(final FLEFRecord person){
		final String name = ReportFormatters.escape(displayText(person));
		return (IndividualReader.isOfType(person) && shared.marks.isDirectAncestor(person)? "**" + name + "**": name);
	}

	private String decorated(final FLEFRecord person, final String name){
		if(!IndividualReader.isOfType(person))
			return name;

		String out = (shared.marks.isDirectAncestor(person)? "**" + name + "**": name);
		final String number = shared.marks.numberOf(person);
		if(config.crossReferences() && number != null && !person.equals(root))
			out += " [" + number + ']';
		return out;
	}

	/** @return	The name of the person as the sentences of the report tell it: the style of the given names and the text of the unknown name apply. */
	String narrativeName(final FLEFRecord person){
		return PersonNames.plain(person, config.givenNames(), config.unknownName());
	}


	public String displayText(final FLEFRecord rec){
		//the style of the given names and the text of the unknown name apply to the individuals
		if((config.givenNames() != GivenNameStyle.ALL || !config.unknownName().isEmpty()) && IndividualReader.isOfType(rec))
			return PersonNames.display(rec, config.givenNames(), config.unknownName());

		final String text = RecordDisplay.describe(rec, model);
		if(!GroupReader.isOfType(rec))
			return text;

		//"Dorato and Pastrelo family (family)": the type is not repeated if the name says it already
		final String type = FLEFRecordHelper.getChildValue(rec, GroupReader.TAG_TYPE);
		final String suffix = (type != null? " (" + type + ")": null);
		return (suffix != null && text.contains(suffix) && Strings.CI.contains(StringUtils.substringBefore(text, suffix), type)
			? Strings.CS.replaceOnce(text, suffix, StringUtils.EMPTY): text);
	}

	public String sourceTitle(final String sourceId){
		final FLEFRecord src = model.getRecordById(sourceId);
		if(src == null)
			return sourceId;
		return SourceReader.displayText(src);
	}

	public String formatInt(final int v){
		return String.format(labels.language().locale(), "%,d", v);
	}

}
