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
package io.github.mtrevisan.familylegacy.sources;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;


/** The bipartite graph between the sources and the individuals and events: load-bearing, shared and isolated sources, unsupported subjects. */
class SourceSupportGraphTest{

	private static FLEFRecord citation(final String sourceId, final String stance){
		return FLEFRecord.createChildWithTag(SourceCitationReader.TAG_SOURCE)
			.addChild(FLEFRecord.createChildWithTagAndValue(SourceCitationReader.TAG_SOURCE, sourceId))
			.addChild(FLEFRecord.createChildWithTagAndValue(SourceCitationReader.TAG_STANCE, stance));
	}

	private static FLEFRecord source(final String id, final String title){
		return FLEFRecord.createMainRecord(id, SourceReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(SourceReader.TAG_TITLE, title));
	}

	/**
	 * <pre>
	 * A: S1, S2, S4 (corroborated); B: S1 only; C: nothing; D: contradicted by S2; event E1: S2 only; S3: cited for nobody.
	 * </pre>
	 */
	private static FLEFModel model(){
		final FLEFModel model = new FLEFModel();
		for(final String id : new String[]{"A", "B", "C", "D"})
			model.addRecord(FLEFRecord.createMainRecord(id, IndividualReader.TYPE));
		model.getRecordById("A")
			.addChild(citation("S1", SourceCitationReader.STANCE_SUPPORTS))
			.addChild(citation("S2", SourceCitationReader.STANCE_SUPPORTS))
			.addChild(citation("S4", SourceCitationReader.STANCE_SUPPORTS));
		model.getRecordById("B")
			.addChild(citation("S1", SourceCitationReader.STANCE_SUPPORTS));
		model.getRecordById("D")
			.addChild(citation("S2", SourceCitationReader.STANCE_CONTRADICTS));
		model.addRecord(FLEFRecord.createMainRecord("E1", EventReader.TYPE)
			.addChild(citation("S2", SourceCitationReader.STANCE_SUPPORTS)));
		model.addRecord(source("S1", "Baptisms"));
		model.addRecord(source("S2", "Census"));
		model.addRecord(source("S3", "Forgotten diary"));
		model.addRecord(source("S4", "Newspaper"));
		return model;
	}

	private static SourceSupportGraph.SourceEntry entry(final SourceSupportGraph graph, final String id){
		return graph.sources().stream()
			.filter(e -> e.source().getId().equals(id))
			.findFirst().orElseThrow();
	}

	private static SourceSupportGraph.SubjectEntry subject(final SourceSupportGraph graph, final String id){
		return graph.subjects().stream()
			.filter(e -> e.subject().getId().equals(id))
			.findFirst().orElseThrow();
	}


	@Test
	void aSourceThatIsTheOnlySupportOfSomethingIsLoadBearing(){
		final SourceSupportGraph graph = SourceSupportGraph.of(model());

		//B depends on S1 alone
		final SourceSupportGraph.SourceEntry s1 = entry(graph, "S1");
		Assertions.assertEquals(SourceSupportGraph.SourceStatus.LOAD_BEARING, s1.status());
		Assertions.assertEquals(2, s1.individuals());
		Assertions.assertEquals(1, s1.soleSupport());
		//the event E1 depends on S2 alone; D is contradicted by it, not supported
		final SourceSupportGraph.SourceEntry s2 = entry(graph, "S2");
		Assertions.assertEquals(SourceSupportGraph.SourceStatus.LOAD_BEARING, s2.status());
		Assertions.assertEquals(2, s2.individuals());
		Assertions.assertEquals(1, s2.events());
		Assertions.assertEquals(1, s2.soleSupport());
		Assertions.assertEquals(1, s2.contradicts());
	}

	@Test
	void aSourceWhoseSubjectsHaveOtherSourcesIsSharedAndOneNobodyCitesIsIsolated(){
		final SourceSupportGraph graph = SourceSupportGraph.of(model());

		Assertions.assertEquals(SourceSupportGraph.SourceStatus.SHARED, entry(graph, "S4").status());
		Assertions.assertEquals(SourceSupportGraph.SourceStatus.ISOLATED, entry(graph, "S3").status());
	}

	@Test
	void theSubjectsAreRatedByHowManySourcesSupportThem(){
		final SourceSupportGraph graph = SourceSupportGraph.of(model());

		Assertions.assertEquals(SourceSupportGraph.SubjectStatus.CORROBORATED, subject(graph, "A").status());
		Assertions.assertEquals(3, subject(graph, "A").supporting());
		Assertions.assertEquals(SourceSupportGraph.SubjectStatus.SINGLE_SOURCE, subject(graph, "B").status());
		Assertions.assertEquals(SourceSupportGraph.SubjectStatus.UNSUPPORTED, subject(graph, "C").status());
		//a source that contradicts does not support
		Assertions.assertEquals(SourceSupportGraph.SubjectStatus.UNSUPPORTED, subject(graph, "D").status());
		Assertions.assertEquals(1, subject(graph, "D").contradicting());
		Assertions.assertEquals(SourceSupportGraph.SubjectStatus.SINGLE_SOURCE, subject(graph, "E1").status());
		//individuals first, then the events
		Assertions.assertEquals("E1", graph.subjects().getLast().subject().getId());
	}

	@Test
	void theEdgesCanBeWalkedFromBothSides(){
		final SourceSupportGraph graph = SourceSupportGraph.of(model());

		Assertions.assertEquals(List.of("A", "B"), graph.linksOfSource("S1").stream()
			.map(link -> link.subject().getId())
			.toList());
		Assertions.assertEquals(List.of("S1", "S2", "S4"), graph.linksOfSubject("A").stream()
			.map(link -> link.source().getId())
			.toList());
		Assertions.assertTrue(graph.linksOfSource("S3").isEmpty());
		Assertions.assertTrue(graph.linksOfSubject("C").isEmpty());
	}

}
