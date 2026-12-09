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
package io.github.mtrevisan.familylegacy.ui.components.searches.service;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import io.github.mtrevisan.familylegacy.search.query.QueryNode;
import org.apache.commons.lang3.StringUtils;

import java.util.Locale;


/**
 * The words of a search definition: what a condition says, in the language of the user. The definition itself ({@link QueryNode}) has no
 * text, so every place that shows one (the tree of the search dialog, a saved search in a list) takes it from here.
 */
public final class QueryLabels{

	private QueryLabels(){}


	/** @return	What the node says, in one line (for a group, how its items are joined; its items are not told). */
	public static String describe(final QueryNode node){
		return switch(node){
			case QueryNode.Group group -> I18N.t(group.operator() == QueryNode.Operator.AND? "query.group.and": "query.group.or")
				+ (group.items().isEmpty()? " " + I18N.t("query.group.empty"): "");
			case QueryNode.Not ignored -> I18N.t("query.not");
			case QueryNode.Name name -> I18N.tf("query.name", name.text());
			case QueryNode.Sex sex -> I18N.tf("query.sex", sex(sex.sex()));
			case QueryNode.Tag tag -> I18N.tf("query.tag", tag.tag());
			case QueryNode.EventDate date -> eventDate(date);
			case QueryNode.EventPlace place -> I18N.tf("query.event_place", event(place.event()), place.place());
			case QueryNode.Has has -> I18N.tf("query.has", fact(has.fact()));
			case QueryNode.Attribute attribute -> (attribute.value() == null
				? I18N.tf("query.attribute", attribute(attribute.attribute()))
				: I18N.tf("query.attribute.value", attribute(attribute.attribute()), attribute.value()));
			case QueryNode.Cites cites -> I18N.tf("query.cites", cites.sourceId());
			case QueryNode.Relative relative -> relation(relative.relation());
		};
	}

	/** @return	The sex, as the editors name it. */
	public static String sex(final SexType sex){
		return I18N.t("enum.individual.sex." + sex.getRawSex());
	}

	/** @return	The type of an event, as the editors name it, with a capital (it starts the condition); {@code null} reads as "any event". */
	public static String event(final String type){
		return StringUtils.capitalize(type == null? I18N.t("query.event.any"): I18N.t("enum.event.type." + type, type));
	}

	/** @return	The type of an attribute, as the editors name it. */
	public static String attribute(final String type){
		return I18N.t("enum.individual_attribute.type." + type, type);
	}

	/** @return	What an individual can have, to complete "Has ...". */
	public static String fact(final QueryNode.Fact fact){
		return I18N.t("query.fact." + fact.name().toLowerCase(Locale.ROOT));
	}

	/** @return	Which relatives a condition is about, as the head of the conditions they must hold. */
	public static String relation(final QueryNode.Relation relation){
		return I18N.t("query.relation." + relation.name().toLowerCase(Locale.ROOT));
	}

	/** @return	How the date of an event is compared with the years. */
	public static String match(final QueryNode.DateMatch match){
		return I18N.t("query.match." + match.name().toLowerCase(Locale.ROOT));
	}


	private static String eventDate(final QueryNode.EventDate date){
		final String event = event(date.event());
		final String text;
		if(date.fromYear() != null && date.toYear() != null)
			text = I18N.tf("query.event_date.between", event, year(date.fromYear()), year(date.toYear()));
		else if(date.fromYear() != null)
			text = I18N.tf("query.event_date.from", event, year(date.fromYear()));
		else
			text = I18N.tf("query.event_date.to", event, year(date.toYear()));
		return (date.match() == QueryNode.DateMatch.WITHIN? text: text + " " + I18N.t("query.event_date.overlaps"));
	}

	/** @return	A year as a number without the grouping separator the locale would put in it. */
	private static String year(final int year){
		return Integer.toString(year);
	}

}
