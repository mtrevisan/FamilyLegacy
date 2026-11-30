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
package io.github.mtrevisan.familylegacy.ui.tools.events;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.social.FanGraph;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContext;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.List;


/** The FAN network: it is in the Event menu, the graph is drawn, and a click on a person tells why the two are connected. */
class FanNetworkDialogTest{

	private static final String FLEF = """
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
				value Anna
			}
		}
		individual I2 {
			name.part {
				type given
				value Bruno
			}
		}
		individual I3 {
			name.part {
				type given
				value Carla
			}
		}
		place P1 {
			name.value Treviso
			type city
		}
		event E1 {
			type birth
			date.value.point.value.full_date 1850-05-01
			place.place P1
		}
		event E2 {
			type death
			date.value.point.value.full_date 1920-03-04
			place.place P1
		}
		event_participation EP1 {
			event E1
			participant.individual I1
			role principal
		}
		event_participation EP2 {
			event E1
			participant.individual I2
			role witness
		}
		event_participation EP3 {
			event E1
			participant.individual I3
			role witness
		}
		event_participation EP4 {
			event E2
			participant.individual I1
			role principal
		}
		event_participation EP5 {
			event E2
			participant.individual I2
			role witness
		}
		""";


	@Test
	void theToolIsInTheEventMenu(){
		final List<String> names = new ArrayList<>();
		EventToolRegistry.analysisTools()
			.forEach(tool -> names.add(tool.getName()));

		Assertions.assertTrue(names.contains(I18N.t("menu.event.fan_network")), names.toString());
	}

	@Test
	void aClickOnAPersonTellsWhyTheTwoAreConnected() throws InvocationTargetException, InterruptedException{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");

		final FLEFModel model = new FLEFParser().parse(FLEF);
		final List<String> texts = new ArrayList<>();
		SwingUtilities.invokeAndWait(() -> {
			final FanNetworkDialog dialog = new FanNetworkDialog(new ToolContext(model, "I1", null, null), "I1");
			texts.add(dialog.answerText());
			dialog.select("I2");
			texts.add(dialog.answerText());
			dialog.dispose();
		});

		Assertions.assertEquals(I18N.t("dialog.fan_network.hint"), texts.get(0));
		Assertions.assertTrue(texts.get(1).contains("Treviso"), texts.get(1));
		Assertions.assertTrue(texts.get(1).contains(I18N.t("enum.event_participation.role.witness")), texts.get(1));
		Assertions.assertTrue(texts.get(1).contains(I18N.tf("text.fan.connection.events", 2)), texts.get(1));
	}

	@Test
	void theGraphIsDrawn() throws InvocationTargetException, InterruptedException{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");

		final FLEFModel model = new FLEFParser().parse(FLEF);
		final int[] colored = new int[1];
		SwingUtilities.invokeAndWait(() -> {
			final FanNetworkDialog dialog = new FanNetworkDialog(new ToolContext(model, "I1", null, null), "I1");
			final FanGraphPanel panel = dialog.graphPanel();
			panel.setSize(700, 460);
			final BufferedImage image = new BufferedImage(700, 460, BufferedImage.TYPE_INT_RGB);
			panel.paint(image.getGraphics());
			for(int x = 0; x < image.getWidth(); x ++)
				for(int y = 0; y < image.getHeight(); y ++)
					if(image.getRGB(x, y) != 0xFFFFFF)
						colored[0] ++;
			dialog.dispose();
		});

		Assertions.assertTrue(colored[0] > 1_000, "the nodes and the edges are painted: " + colored[0]);
	}

	@Test
	void theLabelDropsTheIdentifierAndIsShortened(){
		Assertions.assertEquals("Anna Rossi", FanGraphPanel.labelOf(new FanGraph.Node("I1",
			"Anna Rossi [I1]", false, 0, 0)));
		Assertions.assertTrue(FanGraphPanel.labelOf(new FanGraph.Node("I1",
			"A very long name that does not fit in the label [I1]", false, 0, 0)).endsWith("..."));
	}

}
