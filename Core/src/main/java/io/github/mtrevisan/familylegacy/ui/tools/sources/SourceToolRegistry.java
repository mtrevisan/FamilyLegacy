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
package io.github.mtrevisan.familylegacy.ui.tools.sources;

import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolOperation;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.provenance.EvidenceTraceTool;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.provenance.ProvenanceTool;

import java.util.List;


/**
 * Static catalogue of the operations exposed by the {@code Source} menu.
 * <p>
 * Adding a new tool means adding one line here and one class in this
 * package: the menu bar itself does not change.
 */
public final class SourceToolRegistry{

	private SourceToolRegistry(){
	}


	/** Sources subgroup, in menu order. */
	public static List<ToolOperation> primaryTools(){
		return List.of(
			new NewSourceTool(),
			new SourceManagerTool(),
			new RecordEntryTool(),
			new SourceWorkspaceTool(),
			new SourceSupportTool()
		);
	}

	/** Repositories subgroup. */
	public static List<ToolOperation> repositoryTools(){
		return List.of(
			new NewRepositoryTool(),
			new RepositoryManagerTool()
		);
	}

	/** Documents subgroup. */
	public static List<ToolOperation> documentTools(){
		return List.of(
			new ManageMediaTool()
		);
	}

	/** Citation subgroup. */
	public static List<ToolOperation> citationTools(){
		return List.of(
			new AddCitationTool()
		);
	}

	/** Analysis of the citations. */
	public static List<ToolOperation> analysisTools(){
		return List.of(
			new CitationAnalysisTool(),
			new DocumentationCoverageTool(),
			new PedigreeCompletenessTool(),
			new ProvenanceTool(),
			new EvidenceTraceTool(),
			new StoriesCitingTool(),
			new ConflictDashboardTool()
		);
	}

}
