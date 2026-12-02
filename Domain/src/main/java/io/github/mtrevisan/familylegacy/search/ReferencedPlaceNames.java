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
package io.github.mtrevisan.familylegacy.search;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.places.PlaceNameResolver;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;


/**
 * The names of the places a record points to, so that an event, a historic event, a source, a repository... is found by the name of
 * its place <b>and by the name of any place that contains it</b> ("Veneto" finds the birth in Borgo, that is part of Treviso, that
 * is part of Veneto).
 * <p>
 * The place is the one of the place citation of the record (the child {@code place}, whose own {@code place} is the identifier of a
 * place record). All the names of the place are included (the alternative ones too), and the names of all its containers through
 * every relationship, so every jurisdiction chain of every era is searched, not only the first one.
 * <p>
 * The names of a place are computed once and remembered, since many records share few places; the relationships are indexed when the
 * object is created, so it is meant to be created once and used for many records.
 */
public final class ReferencedPlaceNames{

	private final FLEFModel model;
	private final PlaceNameResolver resolver;
	private final Map<String, List<String>> namesByPlace = new HashMap<>();


	public ReferencedPlaceNames(final FLEFModel model, final PlaceNameResolver resolver){
		this.model = model;
		this.resolver = resolver;
	}


	/**
	 * @param record	The record that may have a place citation.
	 * @return	The names of its place and of the places that contain it, empty if the record has no place or the place is not a record.
	 */
	public List<String> names(final FLEFRecord record){
		final Set<String> names = new LinkedHashSet<>(0);
		final int count = record.childCount();
		for(int i = 0; i < count; i ++){
			final FLEFRecord child = record.childAt(i);
			if(!PlaceCitationReader.TAG_PLACE.equals(child.getTag()))
				continue;

			final String placeId = FLEFRecordHelper.getChildValue(child, PlaceCitationReader.TAG_PLACE);
			if(StringUtils.isNotEmpty(placeId))
				names.addAll(namesByPlace.computeIfAbsent(placeId, this::namesOf));
		}
		return new ArrayList<>(names);
	}

	private List<String> namesOf(final String placeId){
		final List<String> names = new ArrayList<>();
		final FLEFRecord place = model.getRecordById(placeId);
		if(place != null)
			names.addAll(PlaceReader.extractNames(place));
		names.addAll(resolver.containerNames(placeId));
		return names;
	}

}
