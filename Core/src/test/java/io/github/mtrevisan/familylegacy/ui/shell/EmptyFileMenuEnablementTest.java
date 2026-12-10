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
package io.github.mtrevisan.familylegacy.ui.shell;

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.FLEFWriter;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.HeaderReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContext;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolOperation;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.groups.GroupToolRegistry;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.IndividualToolRegistry;
import io.github.mtrevisan.familylegacy.ui.tools.dates.DateToolRegistry;
import io.github.mtrevisan.familylegacy.ui.tools.events.EventToolRegistry;
import io.github.mtrevisan.familylegacy.ui.tools.files.FileToolRegistry;
import io.github.mtrevisan.familylegacy.ui.tools.maintenance.MaintenanceToolRegistry;
import io.github.mtrevisan.familylegacy.ui.tools.places.PlaceToolRegistry;
import io.github.mtrevisan.familylegacy.ui.tools.research.ResearchToolRegistry;
import io.github.mtrevisan.familylegacy.ui.tools.sources.SourceToolRegistry;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import javax.swing.JPanel;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;


/** What the menus offer on a file with no records: an entry that has nothing to work on is grey. */
class EmptyFileMenuEnablementTest{

	/** The entries that work on an empty file: they create the first record, manage records that can be added there, or need none. */
	private static final Set<String> WORK_WITHOUT_RECORDS = Set.of("AddIndividualTool", "NewEventTool", "NewPlaceTool", "NewRepositoryTool",
		"NewSourceTool", "QuickEntryTool", "RecordEntryTool", "HistoricalDateAssistantTool", "RestoreFromBackupTool", "ManageConclusionsTool",
		"ManageEventsTool", "ManageIdentityHypothesesTool", "ManageResearchActivitiesTool", "ManageResearchQuestionsTool",
		"ManageResearchTasksTool");

	private static FLEFModel emptyModel(){
		return new FLEFParser().parse("""
			header {
				protocol {
					name Family LEgacy Format
					version 0.2.0
				}
				date 2026-01-01T00:00:00Z
			}
			""");
	}

	@Test
	void onlyWhatCanWorkWithoutRecordsIsEnabled(){
		final ToolContext context = new ToolContext(emptyModel(), null, new JPanel(), null);

		final List<ToolOperation> tools = new ArrayList<>();
		tools.addAll(IndividualToolRegistry.primaryTools());
		tools.addAll(IndividualToolRegistry.relationshipTools());
		tools.addAll(IndividualToolRegistry.secondaryTools());
		tools.addAll(IndividualToolRegistry.tertiaryTools());
		tools.addAll(IndividualToolRegistry.deleteTools());
		tools.addAll(GroupToolRegistry.primaryTools());
		tools.addAll(GroupToolRegistry.relationshipTools());
		tools.addAll(GroupToolRegistry.tertiaryTools());
		tools.addAll(GroupToolRegistry.navigationTools());
		tools.addAll(GroupToolRegistry.deleteTools());
		tools.addAll(PlaceToolRegistry.primaryTools());
		tools.addAll(PlaceToolRegistry.analysisTools());
		tools.addAll(SourceToolRegistry.primaryTools());
		tools.addAll(SourceToolRegistry.repositoryTools());
		tools.addAll(SourceToolRegistry.documentTools());
		tools.addAll(SourceToolRegistry.citationTools());
		tools.addAll(SourceToolRegistry.analysisTools());
		tools.addAll(EventToolRegistry.primaryTools());
		tools.addAll(EventToolRegistry.referenceTools());
		tools.addAll(EventToolRegistry.analysisTools());
		tools.addAll(ResearchToolRegistry.planningTools());
		tools.addAll(ResearchToolRegistry.analysisTools());
		tools.addAll(ResearchToolRegistry.contextTools());
		tools.addAll(ResearchToolRegistry.reportTools());
		tools.addAll(MaintenanceToolRegistry.primaryTools());
		tools.addAll(MaintenanceToolRegistry.validationTools());
		tools.addAll(MaintenanceToolRegistry.analysisTools());
		tools.addAll(DateToolRegistry.tools());
		tools.addAll(FileToolRegistry.maintenanceTools());
		tools.addAll(FileToolRegistry.exportTools());
		tools.addAll(ApplicationMenuBar.reportOperationGroups().stream()
			.flatMap(List::stream)
			.toList());

		final TreeSet<String> enabled = new TreeSet<>();
		for(final ToolOperation tool : tools)
			if(tool.isEnabled(context) && !WORK_WITHOUT_RECORDS.contains(tool.getClass().getSimpleName()))
				enabled.add(tool.getClass().getSimpleName() + " = " + tool.getName());
		Assertions.assertTrue(enabled.isEmpty(), "enabled with nothing to work on: " + enabled);
	}

	@Test
	void aNewFileHasTheHeaderTheProtocolRequires(){
		final FLEFModel model = new FLEFModel();
		model.setHeader(HeaderReader.create());

		final String written = FLEFWriter.createCompact().writeToString(model);
		final FLEFModel read = new FLEFParser().parse(written);
		Assertions.assertTrue(written.startsWith("header"), written);
		Assertions.assertEquals(HeaderReader.PROTOCOL_NAME, FLEFRecordHelper.getChildValue(read.getHeader(), HeaderReader.TAG_PROTOCOL_NAME));
		Assertions.assertEquals(HeaderReader.PROTOCOL_VERSION, FLEFRecordHelper.getChildValue(read.getHeader(), HeaderReader.TAG_PROTOCOL_VERSION));
		Assertions.assertNotNull(FLEFRecordHelper.getChildValue(read.getHeader(), HeaderReader.TAG_DATE));
	}

}
