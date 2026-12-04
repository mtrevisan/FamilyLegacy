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

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContext;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContexts;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolOperation;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.groups.GroupToolRegistry;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;


class IndividualToolRegistryTest{

	@Test
	void everyConnectHasItsCounterpartInTheRelationshipTools(){
		final var tools = IndividualToolRegistry.relationshipTools();

		Assertions.assertTrue(tools.stream().anyMatch(ConnectPartnerTool.class::isInstance));
		Assertions.assertTrue(tools.stream().anyMatch(ConnectParentTool.class::isInstance));
		Assertions.assertTrue(tools.stream().anyMatch(ConnectChildTool.class::isInstance));
	}

	@Test
	void everyConnectIsDisabledWithoutAnythingSelected(){
		final ToolContext noModel = null;
		final ToolContext emptyFile = ToolContexts.readOnly(new FLEFParser().parse(""), "I1", null);

		for(final ToolOperation tool : List.of(new ConnectPartnerTool(), new ConnectParentTool(), new ConnectChildTool())){
			Assertions.assertFalse(tool.isEnabled(noModel), tool.getClass().getSimpleName());
			Assertions.assertFalse(tool.isEnabled(emptyFile), tool.getClass().getSimpleName());
		}
	}

	@Test
	void deleteIsAloneAndLastInTheMenu(){
		Assertions.assertEquals(1, IndividualToolRegistry.deleteTools().size());
		Assertions.assertInstanceOf(DeleteIndividualTool.class, IndividualToolRegistry.deleteTools().getFirst());
		for(final var group : java.util.List.of(IndividualToolRegistry.primaryTools(), IndividualToolRegistry.relationshipTools(),
				IndividualToolRegistry.secondaryTools(), IndividualToolRegistry.tertiaryTools()))
			Assertions.assertTrue(group.stream().noneMatch(DeleteIndividualTool.class::isInstance));

		Assertions.assertEquals(1, GroupToolRegistry.deleteTools().size());
	}

}
