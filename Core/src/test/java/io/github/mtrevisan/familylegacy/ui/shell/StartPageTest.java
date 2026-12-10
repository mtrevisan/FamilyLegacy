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

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.preferences.UxLevel;
import io.github.mtrevisan.familylegacy.ui.components.projections.individualtree.TreeType;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.AbstractButton;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;


/** What a new file shows (what to do first) and the guided tour that goes with it. */
class StartPageTest{

	private static final String ONE_PERSON = """
		header {
			protocol {
				name Family LEgacy Format
				version 0.2.0
			}
			date 2026-01-01T00:00:00Z
		}
		individual I1 {
			name {
				part {
					type given
					value Anna
				}
			}
		}
		""";


	private static AbstractButton button(final Container container, final String name){
		for(final Component component : container.getComponents()){
			if(component instanceof AbstractButton b && name.equals(b.getName()))
				return b;
			if(component instanceof Container child){
				final AbstractButton found = button(child, name);
				if(found != null)
					return found;
			}
		}
		return null;
	}

	private static FamilyLegacyFrame frame(final FLEFModel model) throws Exception{
		final FamilyLegacyFrame[] frame = new FamilyLegacyFrame[1];
		SwingUtilities.invokeAndWait(() -> {
			frame[0] = new FamilyLegacyFrame(TreeType.FAMILY, model);
			frame[0].setTerminator(() -> {});
		});
		return frame[0];
	}

	private static boolean shown(final FamilyLegacyFrame frame) throws Exception{
		final boolean[] shown = new boolean[1];
		SwingUtilities.invokeAndWait(() -> shown[0] = frame.isStartPageShown());
		return shown[0];
	}

	private static void collect(final JMenu menu, final List<String> labels){
		labels.add(menu.getText());
		for(final Component component : menu.getMenuComponents())
			if(component instanceof JMenu submenu)
				collect(submenu, labels);
			else if(component instanceof JMenuItem item)
				labels.add(item.getText());
	}


	@Test
	void eachButtonStartsItsAction(){
		final AtomicInteger person = new AtomicInteger();
		final AtomicInteger family = new AtomicInteger();
		final AtomicInteger data = new AtomicInteger();
		final AtomicInteger tour = new AtomicInteger();
		final StartPage page = new StartPage(person::incrementAndGet, family::incrementAndGet, data::incrementAndGet,
			tour::incrementAndGet);

		button(page, "startpage.add.person").doClick();
		button(page, "startpage.quick.entry").doClick();
		button(page, "startpage.quick.entry").doClick();
		button(page, "startpage.import").doClick();
		button(page, "startPageTour").doClick();

		Assertions.assertEquals(1, person.get());
		Assertions.assertEquals(2, family.get());
		Assertions.assertEquals(1, data.get());
		Assertions.assertEquals(1, tour.get());
	}

	@Test
	void theActionsOfTheStartPageAreInTheMenusAtTheBeginnersLevel(){
		Assertions.assertEquals(UxLevel.BASIC, new io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.AddIndividualTool().minimumLevel());
		Assertions.assertEquals(UxLevel.BASIC, new io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals.QuickEntryTool().minimumLevel());
		Assertions.assertEquals(UxLevel.BASIC, new io.github.mtrevisan.familylegacy.ui.tools.files.importation.ImportFileTool(List.of()).minimumLevel());
	}

	@Test
	void isShownWhileTheFileHasNobodyAndGoesAwayWithTheFirstPerson() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The window needs a display");
		final FamilyLegacyFrame frame = frame(new FLEFModel());
		try{
			Assertions.assertTrue(shown(frame), "an empty file shows what to do first");

			SwingUtilities.invokeAndWait(() -> frame.replaceModel(new FLEFParser().parse(ONE_PERSON)));
			SwingUtilities.invokeAndWait(() -> {});
			Assertions.assertFalse(shown(frame), "the views are shown once there is somebody");

			SwingUtilities.invokeAndWait(() -> frame.replaceModel(new FLEFModel()));
			SwingUtilities.invokeAndWait(() -> {});
			Assertions.assertTrue(shown(frame));
		}
		finally{
			SwingUtilities.invokeAndWait(frame::dispose);
		}
	}

	@Test
	void theGuidedTourNamesOnlyWhatTheMenusHave() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The window needs a display");
		final FamilyLegacyFrame frame = frame(new FLEFModel());
		try{
			final GuidedTour tour = new GuidedTour(frame);
			final List<String> labels = new ArrayList<>();
			final JMenuBar bar = frame.getJMenuBar();
			for(int i = 0; i < bar.getMenuCount(); i ++)
				collect(bar.getMenu(i), labels);
			final List<String> inMenus = labels.stream()
				.map(label -> label.endsWith("…")? label.substring(0, label.length() - 1): label)
				.toList();

			final var steps = tour.steps();
			Assertions.assertEquals(9, steps.size());
			for(final String mentioned : tour.mentioned())
				Assertions.assertTrue(inMenus.contains(mentioned), "the tour names '" + mentioned + "', which is not in the menus");
			for(final var step : steps){
				Assertions.assertFalse(step.text().contains("{"), "an argument of the text is missing: " + step.title());
				if(step.target() != null)
					Assertions.assertNotNull(step.target().get(), "the menu of the step is not in the bar: " + step.title());
			}
			Assertions.assertNotNull(I18N.t("startpage.title"));
		}
		finally{
			SwingUtilities.invokeAndWait(frame::dispose);
		}
	}

}
