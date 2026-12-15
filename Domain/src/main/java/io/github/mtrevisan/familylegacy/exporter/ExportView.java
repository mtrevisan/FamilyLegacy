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
package io.github.mtrevisan.familylegacy.exporter;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.GroupReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;


/**
 * The genealogy of a model as the formats of the exchange see it, which is shared by all the exporters: FLEF links individuals with
 * relationships (a child to each parent, a partner to the other), while GEDCOM and Gramps have families.
 * <p>
 * A family is derived for each couple (from the partner relationships, the children they have together, and their marriage-like events) and
 * for each parent that has children without a partner. The events of an individual are the ones in which the individual is a principal;
 * the others who take part (witnesses, officiants) are associated to the event.
 * </p>
 */
public final class ExportView{

	/** The events that belong to a family (to the couple) and not to an individual. */
	public static final Set<String> UNION_EVENT_TYPES = Set.of(EventReader.ENUM_TYPE_MARRIAGE, EventReader.ENUM_TYPE_MARRIAGE_BANN,
		EventReader.ENUM_TYPE_MARRIAGE_CONTRACT, EventReader.ENUM_TYPE_MARRIAGE_LICENSE, EventReader.ENUM_TYPE_MARRIAGE_SETTLEMENT,
		EventReader.ENUM_TYPE_ENGAGEMENT, EventReader.ENUM_TYPE_DIVORCE, EventReader.ENUM_TYPE_DIVORCE_FILED, EventReader.ENUM_TYPE_DIVORCE_DECREE,
		EventReader.ENUM_TYPE_ANNULMENT, EventReader.ENUM_TYPE_SEPARATION);

	/** How a child belongs to a family. */
	public enum Pedigree{BIRTH, ADOPTED, FOSTER}


	/**
	 * An event of the model, seen from the individuals.
	 *
	 * @param event	The event.
	 * @param principals	The participations of the individuals the event is about, in the order of the model.
	 * @param others	The participations of the individuals that take part without being the subject (witness, officiant...).
	 */
	public record EventUse(FLEFRecord event, List<FLEFRecord> principals, List<FLEFRecord> others){

		public String type(){
			return StringUtils.defaultString(EventReader.extractType(event)).toLowerCase(Locale.ROOT);
		}

	}

	/**
	 * The participation of an individual in an event that is not about it.
	 *
	 * @param use	The event.
	 * @param participation	The participation record.
	 */
	public record Participation(EventUse use, FLEFRecord participation){}


	/** A child of a family, with the relationship that says it. */
	public record ChildLink(String childId, Pedigree pedigree, FLEFRecord relationship, Map<String, Pedigree> byParent){

		public ChildLink(final String childId, final Pedigree pedigree, final FLEFRecord relationship){
			this(childId, pedigree, relationship, Map.of());
		}

		/** @return	The relationship of the child with the parent (it can differ from the one with the other parent). */
		public Pedigree pedigreeFor(final String parentId){
			return byParent.getOrDefault(parentId, pedigree);
		}

	}


	/** A family: the partners (either may be {@code null}), the children, the events of the couple, the relationship of the couple. */
	public static final class Family{

		private final String partnerA;
		private final String partnerB;
		private final List<ChildLink> children = new ArrayList<>();
		private final List<EventUse> events = new ArrayList<>();
		private FLEFRecord union;
		private FLEFRecord group;


		private Family(final String partnerA, final String partnerB){
			this.partnerA = partnerA;
			this.partnerB = partnerB;
		}


		/** @return	The first partner, the one that comes first in the model, never {@code null}. */
		public String partnerA(){
			return partnerA;
		}

		/** @return	The second partner, {@code null} for a parent alone. */
		public String partnerB(){
			return partnerB;
		}

		public List<ChildLink> children(){
			return children;
		}

		/** @return	The marriage-like events of the couple. */
		public List<EventUse> events(){
			return events;
		}

		/** @return	The relationship that unites the partners ({@code null} if the couple is only known from the children or an event). */
		public FLEFRecord union(){
			return union;
		}

		/** @return	The group of type family that describes it, {@code null} if there is none. */
		public FLEFRecord group(){
			return group;
		}

	}


	private final FLEFModel model;
	private final Map<String, Family> families = new LinkedHashMap<>();
	/** The families each individual is a partner of, filled as they are made. */
	private final Map<String, List<Family>> familiesOfPartner = new HashMap<>();
	private final Map<String, List<Family>> asPartner = new HashMap<>();
	private final Map<String, List<Family>> asChild = new HashMap<>();
	private final Map<String, List<EventUse>> eventsByIndividual = new HashMap<>();
	private final Map<String, List<Participation>> participationsAsOther = new HashMap<>();
	private final Map<String, List<FLEFRecord>> attributesByIndividual = new HashMap<>();
	private final Set<String> usedEvents = new HashSet<>();
	private int stepChildren;
	private boolean splitByPedigree = true;
	private int eventsWithoutIndividual;


	private ExportView(final FLEFModel model){
		this.model = model;
	}


	/** @return	The view of the model. */
	public static ExportView of(final FLEFModel model){
		return of(model, true);
	}

	/**
	 * @param splitByPedigree	Whether the parents that a child has with a different relationship (a birth parent and an adoptive one) are
	 * 	different families (GEDCOM says the relationship of the child with a family); if not, they are the same family, whose links say the
	 * 	relationship with each parent (Gramps does).
	 * @return	The view of the model.
	 */
	public static ExportView of(final FLEFModel model, final boolean splitByPedigree){
		final ExportView view = new ExportView(model);
		view.splitByPedigree = splitByPedigree;
		view.indexAttributes();
		final Map<String, EventUse> events = view.indexEvents();
		view.deriveFamilies(events);
		view.matchGroups();
		view.indexEventsByIndividual(events);
		return view;
	}


	public FLEFModel model(){
		return model;
	}

	public List<Family> families(){
		return List.copyOf(families.values());
	}

	/** @return	The families the individual is a partner in. */
	public List<Family> familiesAsPartner(final String individualId){
		return asPartner.getOrDefault(individualId, List.of());
	}

	/** @return	The families the individual is a child in. */
	public List<Family> familiesAsChild(final String individualId){
		return asChild.getOrDefault(individualId, List.of());
	}

	/** @return	The events of the individual, without the ones of the families. */
	public List<EventUse> eventsOf(final String individualId){
		return eventsByIndividual.getOrDefault(individualId, List.of());
	}

	/** @return	The events that the individual takes part in without being their subject (as a witness, an officiant...). */
	public List<Participation> participationsAsOther(final String individualId){
		return participationsAsOther.getOrDefault(individualId, List.of());
	}

	/** @return	The attributes of the individual, the sex excluded. */
	public List<FLEFRecord> attributesOf(final String individualId){
		return attributesByIndividual.getOrDefault(individualId, List.of());
	}

	/** @return	The number of the events that were written at least once by an individual or a family (the others are the ones nobody owns). */
	public int ownedEvents(){
		return usedEvents.size();
	}

	/** @return	The number of the events with no individual to attach them to. */
	public int eventsWithoutIndividual(){
		return eventsWithoutIndividual;
	}

	/** @return	The number of the step-child relationships, that the formats have no way to say. */
	public int stepChildren(){
		return stepChildren;
	}

	/** @return	The ids of the events written, as an individual or as a family event. */
	public Set<String> usedEvents(){
		return usedEvents;
	}


	private void indexAttributes(){
		for(final FLEFRecord attribute : model.getRecordsByType(IndividualAttributeReader.TYPE)){
			if(IndividualAttributeReader.ENUM_TYPE_SEX.equals(FLEFRecordHelper.getChildValue(attribute, IndividualAttributeReader.TAG_TYPE)))
				continue;

			final String individual = IndividualAttributeReader.extractIndividualId(attribute);
			if(individual != null)
				attributesByIndividual.computeIfAbsent(individual, k -> new ArrayList<>()).add(attribute);
		}
	}

	private Map<String, EventUse> indexEvents(){
		final Map<String, List<FLEFRecord>> principals = new HashMap<>();
		final Map<String, List<FLEFRecord>> others = new HashMap<>();
		for(final FLEFRecord participation : model.getRecordsByType(EventParticipationReader.TYPE)){
			final String individual = FLEFRecordHelper.getChildValue(participation, EventParticipationReader.TAG_PARTICIPANT + "."
				+ EventParticipationReader.TAG_PARTICIPANT_INDIVIDUAL);
			final String event = FLEFRecordHelper.getChildValue(participation, EventParticipationReader.TAG_EVENT);
			if(individual == null || event == null || model.getRecordById(event) == null || model.getRecordById(individual) == null)
				continue;

			final String role = StringUtils.defaultString(FLEFRecordHelper.getChildValue(participation, EventParticipationReader.TAG_ROLE));
			(role.isEmpty() || EventParticipationReader.ENUM_ROLE_PRINCIPAL.equalsIgnoreCase(role)? principals: others)
				.computeIfAbsent(event, k -> new ArrayList<>()).add(participation);
		}

		final Map<String, EventUse> events = new LinkedHashMap<>();
		for(final FLEFRecord event : model.getRecordsByType(EventReader.TYPE)){
			List<FLEFRecord> principal = principals.getOrDefault(event.getId(), List.of());
			List<FLEFRecord> secondary = others.getOrDefault(event.getId(), List.of());
			//an event that has only participants with another role (a deed with a grantor) belongs to them, there is no one else to own it
			if(principal.isEmpty()){
				principal = secondary;
				secondary = List.of();
			}
			if(principal.isEmpty()){
				eventsWithoutIndividual ++;
				continue;
			}
			events.put(event.getId(), new EventUse(event, List.copyOf(principal), List.copyOf(secondary)));
		}
		return events;
	}

	private static String individualOf(final FLEFRecord participation){
		return FLEFRecordHelper.getChildValue(participation, EventParticipationReader.TAG_PARTICIPANT + "."
			+ EventParticipationReader.TAG_PARTICIPANT_INDIVIDUAL);
	}

	private void deriveFamilies(final Map<String, EventUse> events){
		final Map<String, Integer> order = new HashMap<>();
		int index = 0;
		for(final FLEFRecord individual : model.getRecordsByType(IndividualReader.TYPE))
			order.put(individual.getId(), index ++);
		final Comparator<String> byModel = Comparator.comparingInt(id -> order.getOrDefault(id, Integer.MAX_VALUE));

		//the couples that a relationship says
		for(final FLEFRecord relationship : model.getRecordsByType(RelationshipReader.TYPE)){
			if(!RelationshipReader.isTypePartner(RelationshipReader.extractType(relationship)))
				continue;

			final String subject = FLEFRecordHelper.getChildValue(relationship, RelationshipReader.TAG_SUBJECT_INDIVIDUAL);
			final String target = FLEFRecordHelper.getChildValue(relationship, RelationshipReader.TAG_TARGET_INDIVIDUAL);
			if(subject == null || target == null || subject.equals(target) || !order.containsKey(subject) || !order.containsKey(target))
				continue;

			final Family family = family(subject, target, byModel);
			if(family.union == null)
				family.union = relationship;
		}

		//the children: the parents of each pedigree are a family
		final Map<String, Map<Pedigree, List<String>>> parents = new LinkedHashMap<>();
		final Map<String, Map<String, FLEFRecord>> links = new HashMap<>();
		for(final FLEFRecord relationship : model.getRecordsByType(RelationshipReader.TYPE)){
			final String type = RelationshipReader.extractType(relationship);
			if(!RelationshipReader.isTypeChild(type))
				continue;
			if(RelationshipReader.isTypeStepChild(type)){
				stepChildren ++;
				continue;
			}

			final String child = FLEFRecordHelper.getChildValue(relationship, RelationshipReader.TAG_SUBJECT_INDIVIDUAL);
			final String parent = FLEFRecordHelper.getChildValue(relationship, RelationshipReader.TAG_TARGET_INDIVIDUAL);
			if(child == null || parent == null || child.equals(parent) || !order.containsKey(child) || !order.containsKey(parent))
				continue;

			final Pedigree pedigree = pedigreeOf(type);
			final List<String> list = parents.computeIfAbsent(child, k -> new LinkedHashMap<>()).computeIfAbsent(pedigree, k -> new ArrayList<>());
			if(!list.contains(parent))
				list.add(parent);
			links.computeIfAbsent(child, k -> new HashMap<>()).put(pedigree + "|" + parent, relationship);
		}
		if(!splitByPedigree)
			for(final Map.Entry<String, Map<Pedigree, List<String>>> byChild : parents.entrySet()){
				final Map<String, Pedigree> pedigrees = new LinkedHashMap<>();
				for(final Map.Entry<Pedigree, List<String>> byPedigree : byChild.getValue().entrySet())
					for(final String parent : byPedigree.getValue())
						pedigrees.putIfAbsent(parent, byPedigree.getKey());
				final List<String> list = new ArrayList<>(pedigrees.keySet());
				list.sort(byModel);
				for(int i = 0; i < list.size(); i += 2){
					final String second = (i + 1 < list.size()? list.get(i + 1): null);
					final Pedigree pedigree = pedigrees.get(list.get(i));
					final Family family = family(list.get(i), second, byModel);
					final boolean known = family.children.stream().anyMatch(link -> link.childId().equals(byChild.getKey()));
					if(!known)
						family.children.add(new ChildLink(byChild.getKey(), pedigree, links.get(byChild.getKey()).get(pedigree + "|" + list.get(i)),
							pedigrees));
				}
			}
		else
         for(final Map.Entry<String, Map<Pedigree, List<String>>> byChild : parents.entrySet())
            for(final Map.Entry<Pedigree, List<String>> byPedigree : byChild.getValue().entrySet()){
               final List<String> list = new ArrayList<>(byPedigree.getValue());
               list.sort(byModel);
               //two parents form a couple, the others (a third parent) are alone
               int i = 0;
               for(; i + 1 < list.size(); i += 2)
                  addChild(family(list.get(i), list.get(i + 1), byModel), byChild.getKey(), byPedigree.getKey(),
                     links.get(byChild.getKey()).get(byPedigree.getKey() + "|" + list.get(i)));
               if(i < list.size())
                  addChild(family(list.get(i), null, byModel), byChild.getKey(), byPedigree.getKey(),
                     links.get(byChild.getKey()).get(byPedigree.getKey() + "|" + list.get(i)));
            }

		//the events of the couples
		for(final EventUse use : events.values()){
			if(!UNION_EVENT_TYPES.contains(use.type()))
				continue;

			final List<String> principals = new ArrayList<>();
			for(final FLEFRecord participation : use.principals()){
				final String id = individualOf(participation);
				if(!principals.contains(id))
					principals.add(id);
			}
			principals.sort(byModel);
			final Family family = (principals.size() >= 2
				? family(principals.get(0), principals.get(1), byModel)
				: familyOfSingle(principals.getFirst(), byModel));
			family.events.add(use);
			usedEvents.add(use.event().getId());
		}

		for(final Family family : families.values()){
			asPartner.computeIfAbsent(family.partnerA, k -> new ArrayList<>()).add(family);
			if(family.partnerB != null)
				asPartner.computeIfAbsent(family.partnerB, k -> new ArrayList<>()).add(family);
			for(final ChildLink child : family.children)
				asChild.computeIfAbsent(child.childId(), k -> new ArrayList<>()).add(family);
		}
	}

	private static Pedigree pedigreeOf(final String type){
		if(RelationshipReader.isTypeAdoptiveChild(type))
			return Pedigree.ADOPTED;
		return (RelationshipReader.ENUM_TYPE_FOSTER_CHILD.equals(type) || RelationshipReader.ENUM_TYPE_GUARDED_CHILD.equals(type)
			? Pedigree.FOSTER: Pedigree.BIRTH);
	}

	private static void addChild(final Family family, final String child, final Pedigree pedigree, final FLEFRecord relationship){
		for(final ChildLink link : family.children)
			if(link.childId().equals(child) && link.pedigree() == pedigree)
				return;
		family.children.add(new ChildLink(child, pedigree, relationship));
	}

	private Family family(final String a, final String b, final Comparator<String> byModel){
		final boolean swap = (b != null && byModel.compare(a, b) > 0);
		final String first = (swap? b: a);
		final String second = (swap? a: b);
		final String key = first + "|" + StringUtils.defaultString(second);
		Family family = families.get(key);
		if(family == null){
			family = new Family(first, second);
			families.put(key, family);
			familiesOfPartner.computeIfAbsent(first, k -> new ArrayList<>(1)).add(family);
			if(second != null)
				familiesOfPartner.computeIfAbsent(second, k -> new ArrayList<>(1)).add(family);
		}
		return family;
	}

	/** The family an event of a single principal belongs to: the one of the individual alone if it exists, else their only couple. */
	private Family familyOfSingle(final String individual, final Comparator<String> byModel){
		final Family alone = families.get(individual + "|");
		if(alone != null)
			return alone;

		//(through the index of the families by partner: not a walk of all the families for each event)
		final List<Family> ofPartner = familiesOfPartner.getOrDefault(individual, List.of());
		return (ofPartner.size() == 1? ofPartner.getFirst(): family(individual, null, byModel));
	}

	/** Matches each group of type family with the family whose partners are all its members. */
	private void matchGroups(){
		final Map<String, Set<String>> members = new HashMap<>();
		for(final FLEFRecord relationship : model.getRecordsByType(RelationshipReader.TYPE)){
			if(!RelationshipReader.isTypeGroupMember(RelationshipReader.extractType(relationship)))
				continue;

			final String group = FLEFRecordHelper.getChildValue(relationship, RelationshipReader.TAG_TARGET_GROUP);
			final String individual = FLEFRecordHelper.getChildValue(relationship, RelationshipReader.TAG_SUBJECT_INDIVIDUAL);
			if(group != null && individual != null)
				members.computeIfAbsent(group, k -> new HashSet<>()).add(individual);
		}

		//the groups of type family, once (not for each family)
		final List<FLEFRecord> familyGroups = new ArrayList<>();
		for(final FLEFRecord group : model.getRecordsByType(GroupReader.TYPE))
			if(GroupReader.ENUM_TYPE_FAMILY.equalsIgnoreCase(GroupReader.extractType(group)))
				familyGroups.add(group);

		//the groups of family type that each individual is a member of, in the order of the groups: a family looks only at the ones of its
		//first partner
		final Map<String, List<FLEFRecord>> groupsOf = new HashMap<>();
		for(final FLEFRecord group : familyGroups)
			for(final String member : members.getOrDefault(group.getId(), Set.of()))
				groupsOf.computeIfAbsent(member, k -> new ArrayList<>()).add(group);

		final Set<String> taken = new HashSet<>();
		for(final Family family : families.values())
			for(final FLEFRecord group : groupsOf.getOrDefault(family.partnerA, List.of())){
				if(taken.contains(group.getId()))
					continue;

				final Set<String> of = members.getOrDefault(group.getId(), Set.of());
				if(of.contains(family.partnerA) && (family.partnerB == null || of.contains(family.partnerB))){
					family.group = group;
					taken.add(group.getId());
					break;
				}
			}
	}

	private void indexEventsByIndividual(final Map<String, EventUse> events){
		for(final EventUse use : events.values())
			for(final FLEFRecord participation : use.others()){
				final String id = individualOf(participation);
				if(id != null)
					participationsAsOther.computeIfAbsent(id, k -> new ArrayList<>()).add(new Participation(use, participation));
			}
		for(final EventUse use : events.values()){
			if(usedEvents.contains(use.event().getId()))
				continue;

			final Set<String> owners = new HashSet<>();
			for(final FLEFRecord participation : use.principals()){
				final String id = individualOf(participation);
				if(owners.add(id))
					eventsByIndividual.computeIfAbsent(id, k -> new ArrayList<>()).add(use);
			}
			usedEvents.add(use.event().getId());
		}
	}

}
