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
package io.github.mtrevisan.familylegacy.social;

import java.util.List;


/**
 * Why two individuals are connected (see {@link FanConnectionService}): what the records say that the two have in common.
 *
 * @param firstId	the identifier of the first individual
 * @param firstName	the name of the first individual
 * @param secondId	the identifier of the second individual
 * @param secondName	the name of the second individual
 * @param kinship	how the first one is related by blood to the second (such as {@code uncle}), {@code null} if no common ancestor is known
 * @param relationshipTypes	the types of the relationships that directly join the two (such as {@code civil_spouse}), without repetitions
 * @param events	the events the two take part in, the oldest first (the undated last)
 * @param groupIds	the identifiers of the groups both belong to
 * @param places	the names of the places where both have an event
 * @param sourceIds	the identifiers of the sources cited by the records of both (the individual and the events they take part in)
 */
public record FanConnection(String firstId, String firstName, String secondId, String secondName, String kinship,
		List<String> relationshipTypes, List<SharedEvent> events, List<String> groupIds, List<String> places, List<String> sourceIds){

	/**
	 * An event both individuals take part in.
	 *
	 * @param eventId	the identifier of the event
	 * @param firstRole	the role of the first individual
	 * @param secondRole	the role of the second individual
	 */
	public record SharedEvent(String eventId, String firstRole, String secondRole){}


	public FanConnection{
		relationshipTypes = List.copyOf(relationshipTypes);
		events = List.copyOf(events);
		groupIds = List.copyOf(groupIds);
		places = List.copyOf(places);
		sourceIds = List.copyOf(sourceIds);
	}


	/** @return whether nothing was found that joins the two */
	public boolean isEmpty(){
		return (kinship == null && relationshipTypes.isEmpty() && events.isEmpty() && groupIds.isEmpty() && places.isEmpty()
			&& sourceIds.isEmpty());
	}

}
