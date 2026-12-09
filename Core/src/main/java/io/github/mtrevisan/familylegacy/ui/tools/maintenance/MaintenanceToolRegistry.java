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
package io.github.mtrevisan.familylegacy.ui.tools.maintenance;

import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolOperation;
import io.github.mtrevisan.familylegacy.ui.tools.consanguinity.ConsanguinityReportTool;
import io.github.mtrevisan.familylegacy.ui.tools.placeholder.PlaceholderTool;
import io.github.mtrevisan.familylegacy.ui.tools.statistics.StatisticsTool;
import io.github.mtrevisan.familylegacy.ui.tools.validate.ValidateFileTool;

import java.util.List;


/**
 * Static catalogue of the operations exposed by the {@code Tools} menu.
 * <p>
 * The registry is the single point that knows about every tool. Adding
 * a new tool means adding one line here and one class in the appropriate
 * sub-package: the menu bar itself does not change.
 * <p>
 * The order of the returned list is the order in which the tools appear
 * in the menu, so the entries are grouped by kind rather than
 * alphabetically.
 */
public final class MaintenanceToolRegistry{

	private MaintenanceToolRegistry(){}


	public static List<ToolOperation> primaryTools(){
		return List.of(
			new DetectDuplicatesTool(),
			new UnconnectedTreesTool(),
			new MergeIndividualsTool()
		);
	}

	public static List<ToolOperation> validationTools(){
		return List.of(new ValidateFileTool());
	}

	public static List<ToolOperation> analysisTools(){
		return List.of(
			new StatisticsTool(),
			new ConsanguinityReportTool());
	}

	public static List<ToolOperation> chartPlaceholders(){
		return List.of(
			new PlaceholderTool("menu.tools.chart.ancestor"),
			new PlaceholderTool("menu.tools.chart.descendant"),
			new PlaceholderTool("menu.tools.chart.hourglass"),
			new PlaceholderTool("menu.tools.chart.fan"),
			new PlaceholderTool("menu.tools.chart.bowtie"),
			new PlaceholderTool("menu.tools.chart.relationship"),
			new PlaceholderTool("menu.tools.chart.map")
		);
	}

	public static List<ToolOperation> maintenancePlaceholders(){
		return List.of(
			new PlaceholderTool("menu.tools.maintenance.data_cleanup"),
			new PlaceholderTool("menu.tools.maintenance.recompute"),
			new PlaceholderTool("menu.tools.maintenance.backup"),
			new PlaceholderTool("menu.tools.maintenance.restore"),
			new PlaceholderTool("menu.tools.maintenance.plugins")
		);
	}

}
