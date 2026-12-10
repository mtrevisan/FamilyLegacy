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
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.GroupAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.GroupReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.reports.i18n.ReportLabels;
import io.github.mtrevisan.familylegacy.reports.index.RelationIndex;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;


/**
 * Builds a rich, detailed narrative biography for a group/family unit based on
 * its events, union rites (marriage, religious marriage), attributes, and life cycle.
 *
 * <p>Narrative order reflects the group's lifecycle:</p>
 * <ol>
 *   <li>group establishment (explicit founding or union events such as marriage);</li>
 *   <li>residences and geographic locations;</li>
 *   <li>group attributes (social status, organization type);</li>
 *   <li>group dissolution or end.</li>
 * </ol>
 */
public final class GroupNarrator{

	private final FLEFModel model;
	private final RelationIndex idx;
	private final ReportLabels labels;


	public GroupNarrator(final FLEFModel model, final RelationIndex idx, final ReportLabels labels){
		this.model = model;
		this.idx = idx;
		this.labels = labels;
	}


	public String narrate(final FLEFRecord group){
		final List<String> texts = new ArrayList<>();
		for(final IndividualNarrator.Fact fact : narrateFacts(group))
			texts.add(fact.text());
		return String.join(StringUtils.SPACE, texts);
	}

	/** @return	The sentences of {@link #narrate(FLEFRecord)}, one by one, each with the event or the attribute it comes from. */
	public List<IndividualNarrator.Fact> narrateFacts(final FLEFRecord group){
		if(group == null)
			return List.of();

		final List<FLEFRecord> events = idx.eventsOfGroup(group);
		final List<FLEFRecord> attrs = idx.attributesOfGroup(group);

		//a group with no name is told by its id
		final String displayName = StringUtils.defaultIfBlank(GroupReader.extractPrimaryName(group), group.getId());
		final List<IndividualNarrator.Fact> sentences = new ArrayList<>();

		// 1. Check explicit founding or union events (marriages/civil rites)
		final FLEFRecord founding = findEvent(events, EventReader.ENUM_TYPE_MARRIAGE_BANN,
			EventReader.ENUM_TYPE_MARRIAGE_CONTRACT, EventReader.ENUM_TYPE_MARRIAGE_LICENSE,
			EventReader.ENUM_TYPE_MARRIAGE_SETTLEMENT);
		final List<FLEFRecord> unions = findEvents(events, EventReader.ENUM_TYPE_MARRIAGE);

		if(founding != null){
			final String d = labels.dateText(founding);
			final String p = PlaceCitationReader.extractPlace(founding, model);
			sentences.add(new IndividualNarrator.Fact(labels.narrative().groupNarrativeFounding(displayName, d, p), founding));
		}
		else if(!unions.isEmpty()){
			for(final FLEFRecord unionEvt : unions){
				final String type = FLEFRecordHelper.getChildValue(unionEvt, EventReader.TAG_TYPE);
				final String d = labels.dateText(unionEvt);
				final String p = PlaceCitationReader.extractPlace(unionEvt, model);

				final String typeLabel = (type != null? labels.enumValue("enum.event.type", type): labels.narrative().groupUnionDefaultType());
				if(d != null || p != null)
					sentences.add(new IndividualNarrator.Fact(labels.narrative().groupNarrativeUnion(displayName, typeLabel, d, p), unionEvt));
			}
		}
		else
			sentences.add(new IndividualNarrator.Fact(labels.narrative().groupNarrativeFoundingUnknown(displayName), null));

		// 2. Residences and location attributes
		for(final FLEFRecord a : attrs){
			final String t = FLEFRecordHelper.getChildValue(a, GroupAttributeReader.TAG_TYPE);
			if(GroupAttributeReader.ENUM_TYPE_RESIDENCE.equalsIgnoreCase(t)){
				final String v = FLEFRecordHelper.getChildValue(a, GroupAttributeReader.TAG_VALUE);
				final String p = PlaceCitationReader.extractPlace(a, model);
				final String loc = (v != null && !v.isBlank())? v.trim(): p;
				if(loc != null && !loc.isBlank())
					sentences.add(new IndividualNarrator.Fact(labels.narrative().groupNarrativeResidence(displayName, loc), a));
			}
		}

		// 3. Descriptive events/notes attached to group
		for(final FLEFRecord e : events){
			final String type = FLEFRecordHelper.getChildValue(e, EventReader.TAG_TYPE);
			if(EventReader.ENUM_TYPE_MARRIAGE_BANN.equalsIgnoreCase(type)
					|| EventReader.ENUM_TYPE_MARRIAGE_CONTRACT.equalsIgnoreCase(type)
					|| EventReader.ENUM_TYPE_MARRIAGE_LICENSE.equalsIgnoreCase(type)
					|| EventReader.ENUM_TYPE_MARRIAGE_SETTLEMENT.equalsIgnoreCase(type)
					|| isUnionType(type))
				continue;

			final String desc = FLEFRecordHelper.getChildValue(e, EventReader.TAG_DESCRIPTION);
			if(desc != null && !desc.isBlank())
				sentences.add(new IndividualNarrator.Fact(desc.trim(), e));
		}

		// 4. Dissolution
		final FLEFRecord dissolution = findEvent(events, EventReader.ENUM_TYPE_DIVORCE);
		if(dissolution != null){
			final String d = labels.dateText(dissolution);
			final String p = PlaceCitationReader.extractPlace(dissolution, model);
			sentences.add(new IndividualNarrator.Fact(labels.narrative().groupNarrativeDissolution(displayName, d, p), dissolution));
		}

		return sentences;
	}

	private static FLEFRecord findEvent(final List<FLEFRecord> events, final String... types){
		for(final FLEFRecord e : events){
			final String t = FLEFRecordHelper.getChildValue(e, EventReader.TAG_TYPE);
			if(t == null)
				continue;

			for(final String type : types)
				if(type.equalsIgnoreCase(t))
					return e;
		}
		return null;
	}

	private static List<FLEFRecord> findEvents(final List<FLEFRecord> events, final String... types){
		final List<FLEFRecord> out = new ArrayList<>();
		for(final FLEFRecord e : events){
			final String t = FLEFRecordHelper.getChildValue(e, EventReader.TAG_TYPE);
			if(t == null)
				continue;

			for(final String type : types)
				if(type.equalsIgnoreCase(t)){
					out.add(e);

					break;
				}
		}
		return out;
	}

	private static boolean isUnionType(final String type){
		return EventReader.ENUM_TYPE_MARRIAGE.equalsIgnoreCase(type);
	}

}
