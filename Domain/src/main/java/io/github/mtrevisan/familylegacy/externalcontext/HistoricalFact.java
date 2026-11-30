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


/**
 * One entry of a historical dataset: a jurisdiction that a place was under for a time, a historic event, or an archive that holds a kind of
 * record for a place and a time. It has a validity period, the places it is about, and its sources.
 * <p>
 * An answer cites an entry as {@code hist:<id>} ({@code hist:J14}), the way it cites a record of the file as {@code flef:<id>}.
 * </p>
 *
 * @param id	Identifies it in its dataset ({@code J14}, {@code E8}, {@code A3}).
 * @param kind	What it is: for a jurisdiction {@code state}, {@code administration}, {@code civil_registration} or {@code diocese}; for an event
 * 	its type ({@code war}, {@code epidemic}, {@code political_change}...); for an archive {@code archive}.
 * @param title	Its name.
 * @param detail	What it means, in a sentence or two.
 * @param fromYear	The first year it holds, {@code null} if it does not say.
 * @param toYear	The last year it holds, {@code null} if it is still in force (or, for an event, it is of one year).
 * @param when	The date as the sources give it ({@code 17 November 1405}), {@code null} if only the years are known.
 * @param places	The places it is about, in the words the dataset uses.
 * @param sources	Where it comes from: at least one.
 */
public record HistoricalFact(String id, String kind, String title, String detail, Integer fromYear, Integer toYear, String when,
		List<String> places, List<HistorySource> sources){

	public HistoricalFact{
		places = List.copyOf(places);
		sources = List.copyOf(sources);
	}


	/** @return	The address that cites it: {@code hist:J14}. */
	public String address(){
		return HistoricalKnowledge.PREFIX + id;
	}

	/** @return	The years it holds, as a short text ({@code 1339–1797}, {@code since 1866}, {@code 1805}). */
	public String years(){
		if(fromYear == null)
			return (toYear != null? "until " + toYear: "");
		if(toYear == null)
			return (kind.equals("state") || kind.equals("administration") || kind.equals("civil_registration") || kind.equals("diocese")
				|| kind.equals("archive")? "since " + fromYear: Integer.toString(fromYear));
		return (fromYear.equals(toYear)? Integer.toString(fromYear): fromYear + "–" + toYear);
	}

}
