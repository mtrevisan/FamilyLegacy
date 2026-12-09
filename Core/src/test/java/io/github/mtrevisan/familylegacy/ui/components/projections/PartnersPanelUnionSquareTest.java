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
package io.github.mtrevisan.familylegacy.ui.components.projections;

import io.github.mtrevisan.familylegacy.individual.IndividualSummary;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.tree.GenealogyRepository;
import io.github.mtrevisan.familylegacy.ui.components.projections.common.BoxPanelType;
import io.github.mtrevisan.familylegacy.ui.components.projections.common.TreeLayout;
import io.github.mtrevisan.familylegacy.ui.components.projections.individual.PartnersPanel;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.GraphicsEnvironment;


/** The union square of a couple sits on the line between the two boxes, also when the couple has no children (primary box). */
class PartnersPanelUnionSquareTest{

	private static final String FILE = """
		header {
			protocol {
				name Family LEgacy Format
				version 0.2.0
			}
			date 2026-01-01T00:00:00Z
		}
		individual I1 {
			name.part {
				type given
				value Onorio
			}
			sex male
			audit.creation.date 2020-01-01T00:00:00Z
		}
		individual I2 {
			name.part {
				type given
				value Malvina
			}
			sex female
			audit.creation.date 2020-01-01T00:00:00Z
		}
		relationship R1 {
			subject.individual I1
			target.individual I2
			type civil_spouse
			audit.creation.date 2020-01-01T00:00:00Z
		}
		""";


	@Test
	void theSquareOfAChildlessPrimaryCoupleIsOnTheLineBetweenTheBoxes() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless());

		final FLEFModel model = new FLEFParser().parse(FILE);
		final GenealogyRepository repository = new GenealogyRepository(RelationshipReader.BIOLOGICAL, model);
		final IndividualSummary father = repository.getIndividualData(model.getRecordById("I1"));
		final IndividualSummary mother = repository.getIndividualData(model.getRecordById("I2"));

		final PartnersPanel[] panel = new PartnersPanel[1];
		final JFrame[] frame = new JFrame[1];
		SwingUtilities.invokeAndWait(() -> {
			panel[0] = PartnersPanel.create(BoxPanelType.PRIMARY, TreeLayout.VERTICAL, model, repository)
				.withBiologicalParents(father, mother);
			frame[0] = new JFrame();
			frame[0].add(panel[0]);
			frame[0].setSize(900, 400);
			frame[0].setVisible(true);
		});
		try{
			for(int i = 0; i < 3; i ++)
				SwingUtilities.invokeAndWait(() -> {});
			SwingUtilities.invokeAndWait(() -> {
				Component square = null;
				int boxesBottom = 0;
				for(final Component child : panel[0].getComponents())
					if(child.isVisible() && child.getMinimumSize().width == 12 && child.getMinimumSize().height == 12)
						square = child;
					else if(child.isVisible())
						boxesBottom = Math.max(boxesBottom, child.getY() + child.getHeight());
				Assertions.assertNotNull(square);
				//the line is 15 px over the bottom of the boxes: the square is centred on it
				final int center = square.getY() + square.getHeight() / 2;
				Assertions.assertEquals(boxesBottom - 15, center, 1);
			});
		}
		finally{
			SwingUtilities.invokeAndWait(() -> frame[0].dispose());
		}
	}

}
