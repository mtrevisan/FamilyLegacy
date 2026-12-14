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

import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.GroupReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NameReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PreferredSex;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.NormalizedDate;
import io.github.mtrevisan.familylegacy.io.model.readers.date.TemporalSpan;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.reports.index.EventIndex;
import io.github.mtrevisan.familylegacy.reports.index.ReportFormatters;
import io.github.mtrevisan.reports.ReportSection;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;


/**
 * Builds the life story of the root individual: narrative, preferred image,
 * personal data, events, attributes, relationships, notes, cited sources
 * and audit trail.
 *
 * <p>Exhaustively renders all FLEF 0.2.0 attribute and event metadata fields including
 * places, agencies, date ranges, causes, statuses, and linked citations.</p>
 */
public final class IndividualLifeStorySection implements SectionBuilder{

	private final ReportContext ctx;
	private final Function<String, String> contextLabels;


	public IndividualLifeStorySection(final ReportContext ctx){
		this.ctx = ctx;
		this.contextLabels = ctx.contextLabelResolver();
	}


	@Override
	public List<ReportSection> build(){
		if(ctx.isRedacted(ctx.root))
			return buildRedacted();

		final List<ReportSection> out = new ArrayList<>();
		final String who = ReportFormatters.escape(ctx.displayText(ctx.root));

		out.add(new ReportSection.Heading(1, String.format(ctx.labels.lifeOf(), who)));

		//the notes and the texts of the sources that the options send to a section are kept for the sections of the notes and the citations
		ctx.citations().startDeferring();
		try{
			writeNarrative(out);
			writePreferredImage(out);
			writePersonalData(out);
			writeEvents(out);
			writeAttributes(out);
			writeRelationships(out);
			out.addAll(new MediaSection(ctx).inline());
			writeNotes(out);
			writeCitedSourceTitles(out);
		}
		finally{
			ctx.citations().stopDeferring();
		}
		writeAudit(out);

		return out;
	}


	/** The life of an individual that may be living, when the report shows nothing but the name and the role in the family. */
	private List<ReportSection> buildRedacted(){
		final List<ReportSection> out = new ArrayList<>();
		out.add(new ReportSection.Heading(1, String.format(ctx.labels.lifeOf(), ReportFormatters.escape(ctx.displayText(ctx.root)))));

		out.add(new ReportSection.Heading(2, ctx.labels.personalData()));
		final List<String> personal = new ArrayList<>();
		personal.add("**" + ctx.labels.sections().id() + ":** " + ReportFormatters.escape(ReportFormatters.orEmpty(ctx.root.getId())));
		for(final FLEFRecord nameRec : FLEFRecordHelper.findChildren(ctx.root, IndividualReader.TAG_NAME)){
			final String name = ReportFormatters.buildName(nameRec);
			if(!name.isBlank())
				personal.add("**" + ctx.labels.sections().name() + ":** " + ReportFormatters.escape(name));
		}
		out.add(new ReportSection.BulletList(personal));

		writeRelationships(out);
		return out;
	}


	/* ----- Narrative ------------------------------------------------------- */

	private void writeNarrative(final List<ReportSection> out){
		final String narrative = new IndividualNarrator(ctx.model, ctx.index, ctx.labels, ctx::narrativeName, person -> ctx.mention(person, false))
			.narrate(ctx.root);
		if(!narrative.isBlank())
			out.add(new ReportSection.Paragraph(narrative));
		//the stories of the person follow its narrative, if the report wants them there (otherwise they are in the section of the stories)
		if(ctx.config.stories() == StoryPlacement.INLINE)
			out.addAll(ctx.citations().storiesOf(ctx.root));
	}


	/* ----- Preferred image ------------------------------------------------- */

	private void writePreferredImage(final List<ReportSection> out){
		if(!ctx.config.includePictures())
			return;

		final FLEFRecord preferred = FLEFRecordHelper.findChild(ctx.root, IndividualReader.TAG_PREFERRED_IMAGE);
		if(preferred == null)
			return;
		final String uri = IndividualReader.extractPreferredImageUri(ctx.root, ctx.model);
		if(uri == null)
			return;
		final String caption = ctx.labels.sections().preferredImage();
		try{
			out.add(Portraits.image(ctx, ctx.root, preferred, uri, caption));
		}
		catch(final RuntimeException e){
			ReportImages.skipped(uri, e);
			out.add(new ReportSection.Paragraph(
				"[" + ReportFormatters.imageCaption(preferred, caption, ctx.labels) + ": " + uri + "]"));
		}
	}


	/* ----- Personal data --------------------------------------------------- */

	/** @return	The raw value of the preferred sex of the individual, {@code null} if it is undetermined. */
	private String preferredSex(final FLEFRecord individual){
		final SexType sex = PreferredSex.of(individual, ctx.model);
		return (sex != SexType.UNKNOWN? sex.getRawSex(): null);
	}

	private void writePersonalData(final List<ReportSection> out){
		out.add(new ReportSection.Heading(2, ctx.labels.personalData()));
		final List<String> personal = new ArrayList<>();
		personal.add("**" + ctx.labels.sections().id() + ":** "
			+ ReportFormatters.escape(ReportFormatters.orEmpty(ctx.root.getId())));
		personal.add("**" + ctx.labels.sections().sex() + ":** " + ReportFormatters.escape(
			Optional.ofNullable(preferredSex(ctx.root))
				.orElse(ctx.labels.sections().sexUnknown())));

		for(final FLEFRecord nameRec : FLEFRecordHelper.findChildren(ctx.root, IndividualReader.TAG_NAME)){
			final String nameType = FLEFRecordHelper.getChildValue(nameRec, NameReader.TAG_TYPE);
			final String n = ReportFormatters.buildName(nameRec);
			if(n.isBlank())
				continue;

			final StringBuilder line = new StringBuilder();
			line.append("**").append(ctx.labels.sections().name());
			if(nameType != null)
				line.append(StringUtils.SPACE)
					.append('(')
					.append(ReportFormatters.escape(nameType))
					.append(')');
			line.append(":** ")
				.append(ReportFormatters.escape(n));

			// Cultural norms attached to the name.
			final List<String> norms = nameNormTitles(nameRec);
			if(!norms.isEmpty())
				line.append(" — *").append(ctx.labels.sections().nameCulturalNorm())
					.append(":* ")
					.append(ReportFormatters.escape(String.join(", ", norms)));

			//phonetic and transcription variants of each part, on the line of the name (not as lines of their own)
			final List<String> variants = partVariants(nameRec);
			if(!variants.isEmpty())
				line.append(" — ").append(String.join("; ", variants));

			personal.add(line.toString());
		}
		out.add(new ReportSection.BulletList(personal));

		if(ctx.writesNotes() || ctx.config.sources()){
			for(final FLEFRecord nameRec : FLEFRecordHelper.findChildren(ctx.root, IndividualReader.TAG_NAME)){
				final List<ReportSection> provenance = new ArrayList<>();
				if(ctx.writesNotes())
					provenance.addAll(ctx.citations().notes(nameRec));
				if(ctx.config.sources())
					provenance.addAll(ctx.citations().citations(nameRec));
				if(provenance.isEmpty())
					continue;
				final String nameType = FLEFRecordHelper.getChildValue(nameRec, NameReader.TAG_TYPE);
				//the name the provenance is about
				final String name = ReportFormatters.buildName(nameRec);
				out.add(new ReportSection.Heading(3,
					ctx.labels.sections().nameSources() + (nameType != null? " (" + nameType + ")": StringUtils.EMPTY)
						+ (name.isBlank()? StringUtils.EMPTY: ": " + ReportFormatters.escape(name))));
				out.addAll(provenance);
			}
		}
	}

	private List<String> partVariants(final FLEFRecord nameRec){
		final List<String> out = new ArrayList<>();
		for(final FLEFRecord part : nameRec.getChildren()){
			if(!NameReader.TAG_PART.equalsIgnoreCase(part.getTag()))
				continue;
			final List<String> vs = new ArrayList<>();
			for(final FLEFRecord variant : FLEFRecordHelper.findChildren(part, NameReader.TAG_PART_VARIANT)){
				final String v = ReportFormatters.renderNameVariant(variant);
				if(v != null)
					vs.add(v);
			}
			if(vs.isEmpty())
				continue;
			final String partType = FLEFRecordHelper.getChildValue(part, NameReader.TAG_PART_TYPE);
			final String sb = "*" + ReportFormatters.escape(ReportFormatters.orEmpty(ctx.labels.enumValue("enum.part.type", partType))) +
				":* " + ReportFormatters.escape(String.join(", ", vs));
			out.add(sb);
		}
		return out;
	}

	private List<String> nameNormTitles(final FLEFRecord nameRec){
		final List<String> out = new ArrayList<>();
		for(final FLEFRecord cn : FLEFRecordHelper.findChildren(nameRec, NameReader.TAG_CULTURAL_NORM)){
			final String id = cn.getValue();
			if(StringUtils.isEmpty(id))
				continue;
			final String label = ctx.resolveContextLabel(id);
			if(label != null && !label.isBlank())
				out.add(label);
		}
		return out;
	}


	/* ----- Events ---------------------------------------------------------- */

	private void writeEvents(final List<ReportSection> out){
		final List<FLEFRecord> events = ctx.index.eventsOf(ctx.root);
		out.add(new ReportSection.Heading(2, ctx.labels.lifeEvents()));
		if(events.isEmpty()){
			out.add(new ReportSection.Paragraph(ctx.labels.sections().empty()));
			return;
		}
		for(final FLEFRecord evt : chronological(events))
			writeEvent(out, evt);
	}

	/**
	 * Sorts the events by date: the undated birth first, then the dated events (earliest first), then the other undated ones, and
	 * the undated death, burial and cremation last. The sort is stable, so the events with the same date keep their order.
	 */
	static List<FLEFRecord> chronological(final Collection<FLEFRecord> events){
		final Map<FLEFRecord, NormalizedDate> dates = new IdentityHashMap<>();
		for(final FLEFRecord evt : events){
			final TemporalSpan span = DateReader.extractTemporalSpan(FLEFRecordHelper.findChild(evt, EventReader.TAG_DATE));
			dates.put(evt, (span != null? span.start(): null));
		}

		final List<FLEFRecord> sorted = new ArrayList<>(events);
		sorted.sort(Comparator.<FLEFRecord>comparingInt(evt -> undatedRank(evt, dates.get(evt) != null))
			.thenComparing(dates::get, Comparator.nullsLast(Comparator.naturalOrder())));
		return sorted;
	}

	private static int undatedRank(final FLEFRecord evt, final boolean dated){
		if(dated)
			return 1;

		final String type = FLEFRecordHelper.getChildValue(evt, EventReader.TAG_TYPE);
		if(EventReader.ENUM_TYPE_BIRTH.equalsIgnoreCase(type))
			return 0;
		return (EventReader.ENUM_TYPE_DEATH.equalsIgnoreCase(type) || EventReader.ENUM_TYPE_BURIAL.equalsIgnoreCase(type)
			|| EventReader.ENUM_TYPE_CREMATION.equalsIgnoreCase(type)? 3: 2);
	}

	/**
	 * The title of an event of the individual: the type, and for an event in which the individual is not the principal (a witness, a
	 * godparent, ...) whose event it is and the role: {@code birth of Antonio Cesare Gallinaro (witness)}. The role of the principal is
	 * not told: it is the usual one.
	 */
	private String eventTitle(final FLEFRecord evt, final String type){
		final String role = roleOfInEvent(ctx.root, evt);
		if(role == null || role.isBlank() || EventParticipationReader.ENUM_ROLE_PRINCIPAL.equalsIgnoreCase(role))
			return type;

		final List<String> principals = new ArrayList<>();
		for(final EventIndex.Participant participant : ctx.index.participantsOf(evt))
			if(GroupReader.TYPE.equalsIgnoreCase(participant.kind())
					&& EventParticipationReader.ENUM_ROLE_PRINCIPAL.equalsIgnoreCase(participant.role()))
				principals.add(ReportFormatters.escape(GroupReader.displayName(participant.record())));
			else if(IndividualReader.TYPE.equalsIgnoreCase(participant.kind())
					&& EventParticipationReader.ENUM_ROLE_PRINCIPAL.equalsIgnoreCase(participant.role())
					&& !Objects.equals(participant.record().getId(), ctx.root.getId()))
				principals.add(ReportFormatters.escape(ctx.displayText(participant.record())));
		return (principals.isEmpty()? type: ctx.labels.sections().collateralOf(type, String.join(", ", principals)))
			+ " (" + ReportFormatters.escape(role) + ")";
	}

	private void writeEvent(final List<ReportSection> out, final FLEFRecord evt){
		final String type = ReportFormatters.escape(ReportFormatters.orEmpty(
			FLEFRecordHelper.getChildValue(evt, EventReader.TAG_TYPE)));
		final String date = ReportFormatters.escape(ReportFormatters.orEmpty(
			GenealogicalDateHelper.formatEventDate(evt, ctx.labels, contextLabels)));
		final List<ReportSection> block = new ArrayList<>();
		block.add(new ReportSection.Heading(3, eventTitle(evt, (type.isEmpty()? ctx.labels.sections().eventGeneric(): type))
			+ (date.isEmpty()? StringUtils.EMPTY: " — " + date)));

		final List<String> details = new ArrayList<>();

		final String place = PlaceCitationReader.extractPlace(evt, ctx.model);
		if(place != null && !place.isBlank())
			details.add("**" + ctx.labels.sections().place() + ":** " + ReportFormatters.escape(place));

		final String descr = FLEFRecordHelper.getChildValue(evt, EventReader.TAG_DESCRIPTION);
		if(descr != null && !descr.isBlank())
			details.add("**" + ctx.labels.sections().description() + ":** " + ReportFormatters.escape(descr));

		String cause = FLEFRecordHelper.getChildValue(evt, EventReader.TAG_CAUSE_REASON);
		if(cause != null && !cause.isBlank())
			details.add("**" + ctx.labels.sections().cause() + ":** " + ReportFormatters.escape(cause));

		//an event with nothing but the role of the individual (no date, place, description, cause, note, source, ...) says nothing
		final boolean hasData = (!date.isEmpty() || !details.isEmpty());

		if(!details.isEmpty())
			block.add(new ReportSection.BulletList(details));

		final int sizeBeforeExtras = block.size();
		if(ctx.writesNotes())
			block.addAll(ctx.citations().notes(evt));
		if(ctx.config.sources())
			block.addAll(ctx.citations().citations(evt));
		if(ctx.config.evidence())
			ctx.citations()
				.addEvidence(evt, block);
		block.addAll(ctx.citations().audit(evt));
		if(ctx.config.eventFullParticipants())
			appendOtherParticipants(block, evt);

		if(hasData || block.size() > sizeBeforeExtras)
			out.addAll(block);
	}

	private void appendOtherParticipants(final List<ReportSection> out, final FLEFRecord evt){
		final List<EventIndex.Participant> participants = ctx.index.participantsOf(evt);
		if(participants.isEmpty())
			return;
		final List<String> items = new ArrayList<>();
		for(final EventIndex.Participant p : participants){
			if(Objects.equals(p.record().getId(), ctx.root.getId()))
				continue;
			final String role = (p.role() != null && !p.role().isBlank()
				? " — *" + ReportFormatters.escape(p.role()) + "*": StringUtils.EMPTY);
			items.add(ctx.mentionDisplay(p.record())
				+ " [" + ReportFormatters.escape(ReportFormatters.orEmpty(
				ctx.labels.recordKind(p.kind()))) + "]" + role);
		}
		if(!items.isEmpty()){
			out.add(new ReportSection.Heading(4, ctx.labels.sections().eventOtherParticipants()));
			out.add(new ReportSection.BulletList(items));

			for(final EventIndex.Participant p : participants){
				if(Objects.equals(p.record().getId(), ctx.root.getId()))
					continue;
				final List<ReportSection> details =
					ctx.citations().participationDetails(p.participation());
				if(!details.isEmpty()){
					out.add(new ReportSection.Heading(5,
						ctx.displayText(p.record())));
					out.addAll(details);
				}
			}
		}
	}

	private String roleOfInEvent(final FLEFRecord individual, final FLEFRecord event){
		final String evtId = event.getId();
		if(evtId == null)
			return null;
		for(final FLEFRecord ep : ctx.visibleParticipationsOf(evtId)){
			final String eid = FLEFRecordHelper.getChildValue(ep, EventParticipationReader.TAG_EVENT);
			if(!Objects.equals(evtId, eid))
				continue;
			final FLEFRecord pf = FLEFRecordHelper.findChild(ep, EventParticipationReader.TAG_PARTICIPANT);
			if(pf == null)
				continue;
			final FLEFRecord ref = pf.getTheOnlyChild();
			if(!IndividualReader.isOfType(ref))
				continue;
			if(!Objects.equals(individual.getId(), ref.getValue()))
				continue;
			return FLEFRecordHelper.getChildValue(ep, EventParticipationReader.TAG_ROLE);
		}
		return null;
	}


	/* ----- Attributes (Fully Rendered for FLEF 0.2.0) ----------------------- */

	private void writeAttributes(final List<ReportSection> out){
		final List<FLEFRecord> attrs = ctx.index.attributesOf(ctx.root);
		if(attrs.isEmpty())
			return;

		out.add(new ReportSection.Heading(2, ctx.labels.attributes()));
		//an attribute with nothing but its type and value ("sex: female") is a line of a list, not a heading with nothing under it
		final List<String> plain = new ArrayList<>();
		for(final FLEFRecord attr : attrs){
			final List<ReportSection> block = new ArrayList<>();
			writeAttributeDetails(block, attr);
			if(block.size() == 1 && block.getFirst() instanceof final ReportSection.Heading heading){
				plain.add(heading.text());
				continue;
			}

			if(!plain.isEmpty()){
				out.add(new ReportSection.BulletList(List.copyOf(plain)));
				plain.clear();
			}
			out.addAll(block);
		}
		if(!plain.isEmpty())
			out.add(new ReportSection.BulletList(List.copyOf(plain)));
	}

	private void writeAttributeDetails(final List<ReportSection> out, final FLEFRecord attr){
		final String type = FLEFRecordHelper.getChildValue(attr, IndividualAttributeReader.TAG_TYPE);
		final String value = FLEFRecordHelper.getChildValue(attr, IndividualAttributeReader.TAG_VALUE);

		final StringBuilder header = new StringBuilder();
		if(type != null && !type.isBlank()){
			header.append(ReportFormatters.escape(ctx.labels.enumValue("enum.individual_attribute.type", type)));
		}
		if(value != null && !value.isBlank()){
			if(!header.isEmpty()) header.append(": ");
			header.append(ReportFormatters.escape(value));
		}

		out.add(new ReportSection.Heading(3, header.isEmpty()? "Attribute": header.toString()));

		final List<String> details = new ArrayList<>();

		// 1. Place
		final String place = ReportFormatters.resolvePlaceName(ctx.model, attr);
		if(place != null && !place.isBlank()){
			details.add("**" + ctx.labels.sections().place() + ":** " + ReportFormatters.escape(place));
		}

		// 3. Time Span (valid_from - valid_to)
		final String from = GenealogicalDateHelper.formatDateStructure(attr, IndividualAttributeReader.TAG_VALID_FROM, ctx.labels, contextLabels);
		final String to = GenealogicalDateHelper.formatDateStructure(attr, IndividualAttributeReader.TAG_VALID_TO, ctx.labels, contextLabels);
		ReportFormatters.appendValidity(details, ctx.labels, from, to);

		if(!details.isEmpty()){
			out.add(new ReportSection.BulletList(details));
		}

		// 6. Notes, Sources, Evidence & Audit Trail
		if(ctx.writesNotes()){
			out.addAll(ctx.citations().notes(attr));
		}
		if(ctx.config.sources()){
			out.addAll(ctx.citations().citations(attr));
		}
		if(ctx.config.evidence()){
			ctx.citations()
				.addEvidence(attr, out);
		}
		out.addAll(ctx.citations().audit(attr));
	}


	/* ----- Relationships --------------------------------------------------- */

	private void writeRelationships(final List<ReportSection> out){
		out.add(new ReportSection.Heading(2, ctx.labels.relationships()));

		final List<FLEFRecord> declared = new ArrayList<>();
		for(final FLEFRecord rel : ctx.visibleRelationshipsOf(ctx.root.getId())){
			final String subj = rel.extractReferencedId(RelationshipReader.TAG_SUBJECT, IndividualReader.TYPE);
			//(the memberships of a group are told only if the report has the groups)
			if(Objects.equals(ctx.root.getId(), subj)
					&& (ctx.config.groups() || !RelationshipReader.isTypeGroupMember(RelationshipReader.extractType(rel))))
				declared.add(rel);
		}
		if(declared.isEmpty()){
			out.add(new ReportSection.Paragraph(ctx.labels.sections().empty()));
			return;
		}

		for(final FLEFRecord rel : declared)
			writeRelationship(out, rel);
	}

	private static String memberGroupId(final FLEFRecord rel){
		final String direct = FLEFRecordHelper.getChildValue(rel, RelationshipReader.TAG_TARGET_GROUP);
		if(direct != null)
			return direct;
		final FLEFRecord targetNode = FLEFRecordHelper.findChild(rel, RelationshipReader.TAG_TARGET);
		if(targetNode == null)
			return null;
		final FLEFRecord ref = targetNode.getTheOnlyChild();
		if(ref == null)
			return null;
		return (GroupReader.isOfType(ref)? ref.getValue(): null);
	}

	private void writeRelationship(final List<ReportSection> out, final FLEFRecord rel){
		final String relType = ReportFormatters.orEmpty(
			FLEFRecordHelper.getChildValue(rel, RelationshipReader.TAG_TYPE));
		final String role = FLEFRecordHelper.getChildValue(rel, RelationshipReader.TAG_ROLE);
		final String from = GenealogicalDateHelper.formatDateStructure(
			rel, RelationshipReader.TAG_VALID_FROM, ctx.labels, contextLabels);
		final String to = GenealogicalDateHelper.formatDateStructure(
			rel, RelationshipReader.TAG_VALID_TO, ctx.labels, contextLabels);
		final String objectId = rel.extractReferencedId(RelationshipReader.TAG_TARGET, IndividualReader.TYPE);
		final FLEFRecord object = (objectId != null? ctx.model.getRecordById(objectId): null);
		//the other end of the relationship is an individual or a group
		final String groupId = (objectId == null? memberGroupId(rel): null);
		final FLEFRecord group = (groupId != null? ctx.model.getRecordById(groupId): null);
		final String objectLabel = (object != null? ctx.displayText(object)
			: (group != null? ctx.displayText(group): ReportFormatters.orEmpty(StringUtils.defaultIfBlank(objectId, groupId))));

		//"Biological child of Hieronimo Pastrelo (father)": the subject is the child, the other end is the parent (with its role)
		final String typeLabel = StringUtils.capitalize(StringUtils.defaultString(ctx.labels.enumValue("enum.relationship.type", relType)));
		//the kinship term of the other end ("father"): in the title, when the relationship has no role of its own
		String kinTerm = null;
		if(ctx.isVisible(object)){
			final String term = ctx.kinship().shortTerm(object.getId(), ctx.root.getId());
			if(ReportFormatters.isUsefulKinshipTerm(term))
				kinTerm = term;
		}
		final boolean hasRole = (role != null && !role.isBlank());
		final String roleLabel = (hasRole? " (" + ReportFormatters.escape(role.trim()) + ")"
			: (kinTerm != null? " (" + ReportFormatters.escape(kinTerm) + ")": StringUtils.EMPTY));
		if(RelationshipReader.isTypeChild(relType) && !objectLabel.isEmpty())
			out.add(new ReportSection.Heading(3,
				ctx.labels.sections().collateralOf(ReportFormatters.escape(typeLabel), ReportFormatters.escape(objectLabel)) + roleLabel));
		else
			out.add(new ReportSection.Heading(3,
				ReportFormatters.escape(typeLabel)
					+ (objectLabel.isEmpty()? StringUtils.EMPTY: ": " + ReportFormatters.escape(objectLabel))
					+ roleLabel));

		final List<String> meta = new ArrayList<>();
		//(the dates of a relationship of an individual that may be living are not told)
		if(!ctx.isRedacted(rel))
			ReportFormatters.appendValidity(meta, ctx.labels, from, to);
		//(with a role of its own, the kinship term is a line under the title)
		if(hasRole && kinTerm != null && !kinTerm.equalsIgnoreCase(role.trim()))
			meta.add("*" + ReportFormatters.escape(kinTerm) + "*");
		if(!meta.isEmpty())
			out.add(new ReportSection.BulletList(meta));

		if(ctx.writesNotes())
			out.addAll(ctx.citations().notes(rel));
		if(ctx.config.sources())
			out.addAll(ctx.citations().citations(rel));
		if(ctx.config.evidence() && !ctx.isRedacted(rel))
			ctx.citations()
				.addEvidence(rel, out);
		out.addAll(ctx.citations().audit(rel));
	}


	/* ----- Notes / cited source titles / audit ---------------------------- */

	private void writeNotes(final List<ReportSection> out){
		if(!ctx.writesNotes())
			return;
		//the notes of the person, then the ones of the events, the attributes and the relationships that the options moved here
		final List<ReportSection> own = ctx.citations().notesInPlace(ctx.root);
		final List<ReportSection> moved = ctx.citations().takeDeferredNotes();
		if(!own.isEmpty() || !moved.isEmpty()){
			out.add(new ReportSection.Heading(2, ctx.labels.notes()));
			out.addAll(own);
			out.addAll(moved);
		}
		writeStories(out);
	}

	/** The section of the stories: the ones of the person, then the ones of the events, the attributes and the relationships. */
	private void writeStories(final List<ReportSection> out){
		if(ctx.config.stories() != StoryPlacement.SECTION){
			out.addAll(ctx.citations().storyMentions(ctx.root));
			return;
		}

		final List<ReportSection> own = ctx.citations().storiesOf(ctx.root);
		final List<ReportSection> moved = ctx.citations().takeDeferredStories();
		if(!own.isEmpty() || !moved.isEmpty()){
			out.add(new ReportSection.Heading(2, ctx.labels.sections().stories()));
			out.addAll(own);
			out.addAll(moved);
		}
		out.addAll(ctx.citations().storyMentions(ctx.root));
	}

	private void writeCitedSourceTitles(final List<ReportSection> out){
		if(!ctx.config.sources())
			return;
		final List<String> ids = new ArrayList<>(SourceCollector.collect(ctx));
		//the texts of the sources that the options moved here, with the number their citations have
		final List<String> moved = ctx.citations().takeDeferredDetails();
		if(ids.isEmpty() && moved.isEmpty())
			return;
		out.add(new ReportSection.Heading(2, ctx.labels.sections().citations()));
		if(!ids.isEmpty())
			out.add(new ReportSection.BulletList(ids.stream()
				.map(ctx::sourceTitle)
				.toList()));
		if(!moved.isEmpty())
			out.add(new ReportSection.BulletList(moved));
	}

	private void writeAudit(final List<ReportSection> out){
		final List<ReportSection> audit = ctx.citations().audit(ctx.root);
		if(!audit.isEmpty()){
			out.add(new ReportSection.Heading(2, ctx.labels.sections().audit()));
			out.addAll(audit);
		}
	}

}
