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
package io.github.mtrevisan.familylegacy.quality;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.RecordDisplay;
import io.github.mtrevisan.familylegacy.io.model.readers.ContextImpactReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IdentityHypothesisReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceRelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ResearchActivityReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;


/**
 * The rules of the protocol that only the graph of the records tells (they are in the global rules of the protocol, or in the comments of
 * the records), and that {@link ConsistencyService} runs with the others:
 * <ul>
 *   <li>the {@code PARENT_ACTIVITY} chains of the research activities MUST be acyclic (error);</li>
 *   <li>the identity hypotheses SHOULD be unique per unordered pair (warning);</li>
 *   <li>{@code SUCCESSOR_OF} MUST NOT be asserted between the pair of places that {@code MERGED_FROM} or {@code SPLIT_FROM} links, as
 *   they imply succession (error);</li>
 *   <li>a context impact SHOULD NOT combine a context and an impact type that are semantically unusual (warning, see below).</li>
 * </ul>
 * The circles of the derivations of the sources and of the places are found by {@link ConsistencyService}, which reports them once.
 * <p>
 * The impact types that are unusual for a context (the protocol says: <i>historic events commonly EXPLAIN, INFLUENCE, MOTIVATE or
 * CAUSE; cultural norms commonly EXPLAIN, INFLUENCE or CONSTRAIN</i>, and that the implementations SHOULD warn about a combination that
 * seems unusual), so the unusual ones are the others:
 * <table>
 *   <caption>The combinations of the context and of the impact type</caption>
 *   <tr><th>context</th><th>explains</th><th>influences</th><th>constrains</th><th>motivates</th><th>causes</th></tr>
 *   <tr><td>cultural_norm</td><td>usual</td><td>usual</td><td>usual</td><td>unusual</td><td>unusual</td></tr>
 *   <tr><td>historic_event</td><td>usual</td><td>usual</td><td>unusual</td><td>usual</td><td>usual</td></tr>
 * </table>
 * A custom impact type, or none, is never unusual.
 */
final class ProtocolConsistency{

	private static final String KEY_PREFIX = "text.consistency.issue.";
	/** The impact types that are unusual for a cultural norm, and for a historic event. */
	private static final Set<String> UNUSUAL_FOR_CULTURAL_NORM = Set.of(ContextImpactReader.ENUM_IMPACT_TYPE_MOTIVATES,
		ContextImpactReader.ENUM_IMPACT_TYPE_CAUSES);
	private static final Set<String> UNUSUAL_FOR_HISTORIC_EVENT = Set.of(ContextImpactReader.ENUM_IMPACT_TYPE_CONSTRAINS);
	private static final Set<String> SUCCESSION_IMPLIED = Set.of(PlaceRelationshipReader.ENUM_TYPE_MERGED_FROM,
		PlaceRelationshipReader.ENUM_TYPE_SPLIT_FROM);


	private ProtocolConsistency(){}


	/** @return	The issues of the rules above. */
	static List<ConsistencyService.Issue> check(final FLEFModel model){
		final List<ConsistencyService.Issue> issues = new ArrayList<>();
		checkParentActivities(model, issues);
		checkIdentityHypotheses(model, issues);
		checkPlaceSuccession(model, issues);
		checkContextImpacts(model, issues);
		return issues;
	}

	private static ConsistencyService.Issue issue(final ConsistencyService.Severity severity, final String recordId, final String key,
			final Object... arguments){
		return new ConsistencyService.Issue(severity, recordId, I18N.tf(KEY_PREFIX + key, arguments), key);
	}


	private static void checkParentActivities(final FLEFModel model, final List<ConsistencyService.Issue> issues){
		final Map<String, List<String>> parents = new HashMap<>();
		for(final FLEFRecord activity : model.getRecordsByType(ResearchActivityReader.TYPE)){
			final String parent = FLEFRecordHelper.getChildValue(activity, ResearchActivityReader.TAG_PARENT_ACTIVITY);
			if(StringUtils.isBlank(parent) || activity.getId() == null)
				continue;

			if(parent.equals(activity.getId()))
				issues.add(issue(ConsistencyService.Severity.ERROR, activity.getId(), "activity_cycle", activity.getId()));
			else
				parents.computeIfAbsent(activity.getId(), k -> new ArrayList<>(1))
					.add(parent);
		}
		for(final List<String> circle : ConsistencyService.circles(parents))
			issues.add(issue(ConsistencyService.Severity.ERROR, circle.getFirst(), "activity_cycle", String.join(", ", circle)));
	}

	private static void checkIdentityHypotheses(final FLEFModel model, final List<ConsistencyService.Issue> issues){
		final Map<String, List<String>> byPair = new LinkedHashMap<>();
		for(final FLEFRecord hypothesis : model.getRecordsByType(IdentityHypothesisReader.TYPE)){
			final List<FLEFRecord> identities = FLEFRecordHelper.findChildren(hypothesis, IdentityHypothesisReader.TAG_IDENTITY);
			if(identities == null || identities.size() != 2 || hypothesis.getId() == null)
				continue;

			final String first = candidate(identities.get(0));
			final String second = candidate(identities.get(1));
			if(first == null || second == null)
				continue;

			//the order of the two is not relevant
			final String key = (first.compareTo(second) <= 0? first + "|" + second: second + "|" + first);
			byPair.computeIfAbsent(key, k -> new ArrayList<>(1))
				.add(hypothesis.getId());
		}
		for(final Map.Entry<String, List<String>> entry : byPair.entrySet())
			if(entry.getValue().size() > 1){
				final int bar = entry.getKey().indexOf('|');
				issues.add(issue(ConsistencyService.Severity.WARNING, entry.getValue().getFirst(), "identity_duplicate",
					entry.getKey().substring(0, bar), entry.getKey().substring(bar + 1), String.join(", ", entry.getValue())));
			}
	}

	/** @return	The id of the record of an identity candidate: the value of the field, or of the arm of the {@code oneof} it holds. */
	private static String candidate(final FLEFRecord identity){
		final String value = identity.getValue();
		if(StringUtils.isNotBlank(value))
			return value;

		final FLEFRecord arm = identity.getTheOnlyChild();
		return (arm != null && StringUtils.isNotBlank(arm.getValue())? arm.getValue(): null);
	}

	private static void checkPlaceSuccession(final FLEFModel model, final List<ConsistencyService.Issue> issues){
		//the places that a merger or a division links, by unordered pair, and the relationships of the succession that link them too
		final Map<String, String> implied = new TreeMap<>();
		final Map<String, List<String>> successors = new TreeMap<>();
		for(final FLEFRecord relationship : model.getRecordsByType(PlaceRelationshipReader.TYPE)){
			final String type = PlaceRelationshipReader.extractType(relationship);
			final String subject = endpoint(relationship, PlaceRelationshipReader.TAG_SUBJECT);
			final String target = endpoint(relationship, PlaceRelationshipReader.TAG_TARGET);
			if(type == null || subject == null || target == null || relationship.getId() == null)
				continue;

			final String key = (subject.compareTo(target) <= 0? subject + "|" + target: target + "|" + subject);
			if(SUCCESSION_IMPLIED.contains(type.toLowerCase(Locale.ROOT)))
				implied.putIfAbsent(key, type.toLowerCase(Locale.ROOT));
			else if(PlaceRelationshipReader.ENUM_TYPE_SUCCESSOR_OF.equalsIgnoreCase(type))
				successors.computeIfAbsent(key, k -> new ArrayList<>(1))
					.add(relationship.getId());
		}
		for(final Map.Entry<String, List<String>> entry : successors.entrySet()){
			final String type = implied.get(entry.getKey());
			if(type == null)
				continue;

			final int bar = entry.getKey().indexOf('|');
			for(final String id : entry.getValue())
				issues.add(issue(ConsistencyService.Severity.ERROR, id, "succession_redundant", entry.getKey().substring(0, bar),
					entry.getKey().substring(bar + 1), type.toUpperCase(Locale.ROOT)));
		}
	}

	private static String endpoint(final FLEFRecord relationship, final String tag){
		final FLEFRecord end = FLEFRecordHelper.findChild(relationship, tag);
		final FLEFRecord reference = (end != null? end.getTheOnlyChild(): null);
		return (reference != null? reference.getValue(): null);
	}

	private static void checkContextImpacts(final FLEFModel model, final List<ConsistencyService.Issue> issues){
		for(final FLEFRecord impact : model.getRecordsByType(ContextImpactReader.TYPE)){
			final String type = StringUtils.lowerCase(ContextImpactReader.extractImpactType(impact));
			final FLEFRecord context = FLEFRecordHelper.findChild(impact, ContextImpactReader.TAG_CONTEXT);
			final FLEFRecord arm = (context != null? context.getTheOnlyChild(): null);
			if(type == null || arm == null || arm.getTag() == null)
				continue;

			final String kind = arm.getTag().toLowerCase(Locale.ROOT);
			final boolean unusual = (ContextImpactReader.TAG_CONTEXT_CULTURAL_NORM.equals(kind)? UNUSUAL_FOR_CULTURAL_NORM.contains(type)
				: ContextImpactReader.TAG_CONTEXT_HISTORIC_EVENT.equals(kind) && UNUSUAL_FOR_HISTORIC_EVENT.contains(type));
			if(unusual){
				final FLEFRecord source = (arm.getValue() != null? model.getRecordById(arm.getValue()): null);
				issues.add(issue(ConsistencyService.Severity.WARNING, impact.getId(), "context_impact_unusual", impact.getId(),
					type, (source != null? RecordDisplay.describe(source, model): arm.getValue()),
					kind));
			}
		}
	}

}
