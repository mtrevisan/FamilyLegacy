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
package io.github.mtrevisan.familylegacy.ui.assistant;

import io.github.mtrevisan.familylegacy.assistant.AssistantCategory;
import io.github.mtrevisan.familylegacy.assistant.AssistantContext;
import io.github.mtrevisan.familylegacy.assistant.AssistantContributor;
import io.github.mtrevisan.familylegacy.assistant.Diagnostic;
import io.github.mtrevisan.familylegacy.assistant.DiagnosticAction;
import io.github.mtrevisan.familylegacy.assistant.DiagnosticProvider;
import io.github.mtrevisan.familylegacy.assistant.chronology.ChronologyAssistantContributor;
import io.github.mtrevisan.familylegacy.importer.gedcom.GEDCOMNode;
import io.github.mtrevisan.familylegacy.importer.gedcom.GEDCOMParser;
import io.github.mtrevisan.familylegacy.importer.gedcom.converters.GEDCOMToFLEFConverter;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.ui.assistant.conclusion.ConclusionAssistantContributor;
import io.github.mtrevisan.familylegacy.ui.handlers.HandlerRegistry;
import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;


class OpenRecordsActionTest{

	/** Bruno (1840) is a child of Anna (1850) and has two births. */
	private static final String GEDCOM = """
		0 HEAD
		1 CHAR UTF-8
		0 @I1@ INDI
		1 NAME Anna /Rossi/
		1 SEX F
		1 BIRT
		2 DATE 1 JAN 1850
		0 @I2@ INDI
		1 NAME Bruno /Rossi/
		1 SEX M
		1 BIRT
		2 DATE 1 JAN 1840
		1 BIRT
		2 DATE 1 JAN 1845
		1 FAMC @F1@
		0 @F1@ FAM
		1 WIFE @I1@
		1 CHIL @I2@
		""";


	private static FLEFModel convert() throws IOException{
		final List<GEDCOMNode> roots = new GEDCOMParser().parse(new StringReader(GEDCOM));
		return new GEDCOMToFLEFConverter().convert(roots);
	}

	private static Diagnostic diagnostic(final DiagnosticAction action, final List<String> recordIds){
		return new Diagnostic(Diagnostic.Severity.WARNING, AssistantCategory.DIAGNOSTICS, "title", "explanation", recordIds, action);
	}

	private static DiagnosticAction action(final String title){
		return new DiagnosticAction(){
			@Override
			public String title(){
				return title;
			}

			@Override
			public void execute(final AssistantContext context){}
		};
	}


	@Test
	void theActionsOfAFinding(){
		final DiagnosticAction draft = action("draft");

		//the action the finding carries comes first (Enter), then the opening of the records (Ctrl+Enter)
		final List<DiagnosticAction> both = DiagnosticActions.of(diagnostic(draft, List.of("I1")));
		Assertions.assertEquals(2, both.size());
		Assertions.assertSame(draft, both.getFirst());
		Assertions.assertEquals("Open the Records…", both.get(1).title());

		//without an action of its own, the opening of the records is the first one
		final List<DiagnosticAction> onlyRecords = DiagnosticActions.of(diagnostic(null, List.of("I1")));
		Assertions.assertEquals(1, onlyRecords.size());
		Assertions.assertEquals("Open the Records…", onlyRecords.getFirst().title());

		//a finding about nothing in particular has nothing to open
		Assertions.assertEquals(List.of(draft), DiagnosticActions.of(diagnostic(draft, List.of())));
		Assertions.assertTrue(DiagnosticActions.of(diagnostic(null, List.of())).isEmpty());
	}

	@Test
	void everyFindingOfTheAssistantsCanOpenItsRecords() throws IOException{
		final FLEFModel model = convert();
		final AssistantContext context = new SwingAssistantContext(null, null, model);
		final List<Diagnostic> findings = new ArrayList<>();
		for(final AssistantContributor contributor : List.of(new ChronologyAssistantContributor(),
				new ConclusionAssistantContributor()))
			contributor.diagnosticProviders().forEach(provider -> findings.addAll(provider.diagnose(context)));

		Assertions.assertFalse(findings.isEmpty());
		for(final Diagnostic finding : findings){
			Assertions.assertFalse(DiagnosticActions.of(finding).isEmpty(), finding.title());
			//the records of the finding are the ones of the model, with an editor
			final List<FLEFRecord> records = OpenRecordsAction.records(model, finding.recordIds());
			Assertions.assertFalse(records.isEmpty(), finding.title());
			Assertions.assertEquals(finding.recordIds().size(), records.size(), finding.title() + StringUtils.SPACE + finding.recordIds());
		}
		//the conclusion findings keep the draft as the first action
		Assertions.assertTrue(findings.stream().anyMatch(f -> f.action() != null
			&& DiagnosticActions.of(f).getFirst() == f.action()));
	}

	@Test
	void theEditorOfEveryRecordOfAFindingCanBeBuilt() throws IOException{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The editors need a display");
		final FLEFModel model = convert();
		final AssistantContext context = new SwingAssistantContext(null, null, model);
		final List<String> types = new ArrayList<>();
		for(final AssistantContributor contributor : List.of(new ChronologyAssistantContributor(),
				new ConclusionAssistantContributor()))
			for(final DiagnosticProvider provider : contributor.diagnosticProviders())
				for(final Diagnostic finding : provider.diagnose(context))
					for(final FLEFRecord record : OpenRecordsAction.records(model, finding.recordIds())){
						//what the action does, but for showing the editor
						Assertions.assertNotNull(HandlerRegistry.getHandler(record.getTag())
							.createEditDialog(null, model, record), record.getId());
						types.add(record.getTag());
					}

		//individuals, events and relationships
		Assertions.assertTrue(types.contains("relationship") && types.contains("individual") && types.contains("event"), types.toString());
	}

	@Test
	void recordsThatAreGoneAreLeftOut() throws IOException{
		final FLEFModel model = convert();
		final String individual = model.getRecordsByType(IndividualReader.TYPE).getFirst().getId();

		final List<FLEFRecord> records = OpenRecordsAction.records(model, List.of("NOT-THERE", individual, individual));

		Assertions.assertEquals(1, records.size());
		Assertions.assertEquals(individual, records.getFirst().getId());
		Assertions.assertTrue(OpenRecordsAction.records(model, List.of("NOT-THERE")).isEmpty());
	}

	@Test
	void aRecordIsListedByItsTypeItsNameAndItsIdentifier() throws IOException{
		final FLEFModel model = convert();
		final FLEFRecord anna = model.getRecordsByType(IndividualReader.TYPE).stream()
			.filter(r -> OpenRecordsAction.describe(model, r).contains("Anna"))
			.findFirst()
			.orElseThrow();

		final String description = OpenRecordsAction.describe(model, anna);

		Assertions.assertTrue(description.contains("[" + anna.getId() + "]"), description);
		Assertions.assertTrue(description.startsWith("Individual") || description.toLowerCase(Locale.ROOT).startsWith("individual"), description);
	}

	@Test
	void theChooserOpensTheSelectedRecordAndStays() throws IOException{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The list needs a display");
		final FLEFModel model = convert();
		final List<FLEFRecord> records = model.getRecordsByType(IndividualReader.TYPE);
		final List<FLEFRecord> opened = new ArrayList<>();

		final RecordChooserDialog chooser = new RecordChooserDialog(null, model, records,
			(owner, m, record) -> opened.add(record));
		Assertions.assertEquals(records, chooser.records());

		//the first record is selected
		chooser.openSelected();
		chooser.select(1);
		chooser.openSelected();
		chooser.openSelected();

		Assertions.assertEquals(List.of(records.get(0), records.get(1), records.get(1)), opened);
		//nothing is changed by opening
		Assertions.assertEquals(records.size(), model.getRecordsByType(IndividualReader.TYPE).size());
	}


	@Test
	void theIdentifierOfARecordIsWrittenOnceWhateverItsTextSays() throws IOException{
		final FLEFModel model = convert();

		for(final FLEFRecord record : model.getRecords()){
			final String description = OpenRecordsAction.describe(model, record);
			final String tag = "[" + record.getId() + "]";
			Assertions.assertEquals(description.indexOf(tag), description.lastIndexOf(tag), description);
			Assertions.assertTrue(description.contains(tag), description);
		}
	}

}
