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
package io.github.mtrevisan.familylegacy.ai.context;

import io.github.mtrevisan.familylegacy.externalcontext.HistoricalFact;
import io.github.mtrevisan.familylegacy.externalcontext.HistoricalKnowledge;
import io.github.mtrevisan.familylegacy.externalcontext.HistorySource;

import java.util.List;
import java.util.Locale;
import java.util.Optional;


/** A small historical dataset for the tests of the contexts: Treviso only, with a few jurisdictions, an event and an archive. */
final class FakeHistory implements HistoricalKnowledge{

	static final HistorySource SOURCE = new HistorySource("S1", "A history of Treviso", "https://example.org/treviso");

	private static final HistoricalFact REPUBLIC = new HistoricalFact("J1", "state", "Republic of Venice", "Venetian rule.", 1339, 1797, null,
		List.of("Treviso"), List.of(SOURCE));
	private static final HistoricalFact NAPOLEONIC = new HistoricalFact("J7", "state", "Kingdom of Italy (Napoleonic)", "Napoleonic rule.", 1806,
		1814, null, List.of("Treviso"), List.of(SOURCE));
	private static final HistoricalFact CIVIL = new HistoricalFact("J16", "civil_registration", "Napoleonic civil registers",
		"Kept by the municipalities.", 1806, 1815, null, List.of("Treviso"), List.of(SOURCE));
	private static final HistoricalFact LOMBARDY = new HistoricalFact("J13", "state", "Kingdom of Lombardy-Venetia", "Austrian rule.", 1815, 1866,
		null, List.of("Treviso"), List.of(SOURCE));
	private static final HistoricalFact EVENT = new HistoricalFact("E7", "territorial_change", "Annexation to the Kingdom of Italy",
		"The Veneto is annexed.", 1806, null, "30 March 1806", List.of("Treviso"), List.of(SOURCE));
	private static final HistoricalFact ARCHIVE = new HistoricalFact("A1", "archive", "Archivio di Stato di Treviso: civil registers",
		"civil_registration: the registers of the department.", 1806, 1815, null, List.of("Treviso"), List.of(SOURCE));


	private static boolean inTreviso(final String place){
		return (place != null && place.toLowerCase(Locale.ROOT).contains("treviso"));
	}

	@Override
	public String description(){
		return "Treviso (test), version 0";
	}

	@Override
	public List<HistoricalFact> jurisdictions(final String place, final int year){
		if(!inTreviso(place))
			return List.of();

		return List.of(REPUBLIC, NAPOLEONIC, CIVIL, LOMBARDY).stream()
			.filter(fact -> fact.fromYear() <= year && year <= fact.toYear())
			.toList();
	}

	@Override
	public List<HistoricalFact> events(final String place, final int fromYear, final int toYear){
		return (inTreviso(place) && EVENT.fromYear() >= fromYear && EVENT.fromYear() <= toYear? List.of(EVENT): List.of());
	}

	@Override
	public List<HistoricalFact> archives(final String place, final int fromYear, final int toYear){
		return (inTreviso(place) && ARCHIVE.fromYear() <= toYear && ARCHIVE.toYear() >= fromYear? List.of(ARCHIVE): List.of());
	}

	@Override
	public Optional<HistoricalFact> find(final String id){
		return List.of(REPUBLIC, NAPOLEONIC, CIVIL, LOMBARDY, EVENT, ARCHIVE).stream()
			.filter(fact -> fact.id().equals(id))
			.findFirst()
			.or(() -> (id.equals("S1")? Optional.of(new HistoricalFact("S1", "source", SOURCE.citation(), SOURCE.url(), null, null, null, List.of(),
				List.of(SOURCE))): Optional.empty()));
	}

}
