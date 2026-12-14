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
package io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals;

import io.github.mtrevisan.familylegacy.tree.GenealogyRepository;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolOperation;

import java.util.List;
import java.util.function.Supplier;


/** Static catalogue of the operations exposed by the {@code Individual} menu. */
public final class IndividualToolRegistry{

	private IndividualToolRegistry(){}


	/** CRUD tools. */
	public static List<ToolOperation> primaryTools(){
		return List.of(
			new EditIndividualTool(),
			new AddIndividualTool(),
			new QuickEntryTool(),
			new DraftStoryTool()
		);
	}

	/** Relationship tools. */
	public static List<ToolOperation> relationshipTools(){
		return List.of(
			new AddPartnerTool(),
			new AddParentTool(),
			new AddChildTool(),
			new ConnectPartnerTool(),
			new ConnectParentTool(),
			new ConnectChildTool(),
			new PasteAsPartnerTool(),
			new PasteAsParentTool(),
			new PasteAsChildTool()
		);
	}

	/** Moving tools. */
	public static List<ToolOperation> secondaryTools(){
		return List.of(
			new RelocateIndividualTool()
		);
	}

	/** CRUD tools. */
	public static List<ToolOperation> tertiaryTools(){
		return List.of(
			new UnlinkIndividualRelationshipsTool()
		);
	}

	/** Navigation and analysis tools. */
	public static List<ToolOperation> navigationTools(final Supplier<GenealogyRepository> repository){
		return List.of(
			new SetAsRootTool(),
			new KinshipCalculatorTool(repository),
			new IndividualCareerTool(),
			new ConsanguinityLoopsTool(),
			new RelativesTool()
		);
	}

	/** The tool that removes the individual: last in the menu. */
	public static List<ToolOperation> deleteTools(){
		return List.of(
			new DeleteIndividualTool()
		);
	}

}
