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
package io.github.mtrevisan.familylegacy.externalcontext;

import java.util.List;
import java.util.Optional;


/**
 * What is known of the history of the places of a file, as a dataset that a plugin brings (found as a {@link java.util.ServiceLoader}
 * provider, see {@link HistoricalKnowledges}): which state, administration and diocese a place was under in a year, how civil status was
 * recorded, which events happened, and where the records of a place and a time are kept.
 * <p>
 * It is data, not an opinion: every entry has a source, a validity period and an area, and the dataset has a version. Whoever uses it
 * cites the entries ({@link HistoricalFact#address()}) so that what is said of history can be checked.
 * </p>
 * <p>
 * A place is given as text, the way the file writes it: the complete name with its containers ({@code Borgo, Treviso, Veneto}). The dataset
 * knows the names it recognises in it, without regard to capitals and accents. A place that the dataset does not cover has no entry: the
 * absence of an answer is not an answer.
 * </p>
 */
public interface HistoricalKnowledge{

	/** What an address of an entry starts with. */
	String PREFIX = "hist:";


	/** @return	What the dataset covers and its version ({@code Veneto 1450–1900, version 1.0.0}). */
	String description();

	/**
	 * @param place	The place, as the file writes it.
	 * @param year	The year.
	 * @return	The jurisdictions the place was under in the year (the states, the administrations, the dioceses, how civil status was recorded),
	 * 	the broadest first; none if the dataset does not cover the place or the year. A year of transition has both.
	 */
	List<HistoricalFact> jurisdictions(String place, int year);

	/**
	 * @param place	The place, {@code null} for every place of the dataset.
	 * @param fromYear	The first year.
	 * @param toYear	The last year.
	 * @return	The events of the place in the years, in chronological order.
	 */
	List<HistoricalFact> events(String place, int fromYear, int toYear);

	/**
	 * @param place	The place.
	 * @param fromYear	The first year of the time looked at.
	 * @param toYear	The last year.
	 * @return	The archives that hold records of the place in those years, with what they hold.
	 */
	List<HistoricalFact> archives(String place, int fromYear, int toYear);

	/** @return	The entry with the identifier ({@code J14}, without the prefix), or a source ({@code S4}) as an entry of kind {@code source}. */
	Optional<HistoricalFact> find(String id);

	/** @return	Whether the identifier is of an entry or of a source of the dataset. */
	default boolean knows(final String id){
		return find(id).isPresent();
	}

}
