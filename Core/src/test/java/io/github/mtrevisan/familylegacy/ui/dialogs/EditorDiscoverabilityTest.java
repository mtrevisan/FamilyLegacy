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
package io.github.mtrevisan.familylegacy.ui.dialogs;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.ui.handlers.HandlerRegistry;
import io.github.mtrevisan.familylegacy.ui.handlers.IndividualHandler;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JList;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.border.TitledBorder;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.event.KeyEvent;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;


/** What a beginner needs to find in an editor: how to add to an empty list, how to cancel, and the common event types first. */
class EditorDiscoverabilityTest{

	@Test
	void theEmptyListSaysHowToAddAndInsertIsBound() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final FLEFModel model = DialogsEscapeTest.convert();
		final JDialog[] holder = new JDialog[1];
		SwingUtilities.invokeAndWait(() -> holder[0] = (JDialog)HandlerRegistry.getHandler(IndividualHandler.TYPE).createNewDialog(null, model).window());
		final JDialog dialog = holder[0];
		try{
			final List<JList<?>> lists = new ArrayList<>();
			collect(dialog.getContentPane(), lists);
			Assertions.assertFalse(lists.isEmpty());
			for(final JList<?> list : lists){
				final Object binding = list.getInputMap(JComponent.WHEN_FOCUSED).get(KeyStroke.getKeyStroke(KeyEvent.VK_INSERT, 0));
				Assertions.assertNotNull(binding, "Insert does not add to a list: " + title(list));
				Assertions.assertNotNull(list.getActionMap().get(binding));
			}
			final String hint = I18N.t("placeholder.list.no_items");
			Assertions.assertTrue(hint.contains("Insert") && hint.toLowerCase(Locale.ROOT).contains("right-click"), hint);
		}
		finally{
			SwingUtilities.invokeAndWait(dialog::dispose);
		}
	}

	@Test
	void theWindowCloseButtonDiscardsLikeEsc() throws IOException, Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final FLEFModel model = DialogsEscapeTest.convert();
		final int records = model.getRecords().size();
		final JDialog[] holder = new JDialog[1];
		SwingUtilities.invokeAndWait(() -> {
			holder[0] = (JDialog)HandlerRegistry.getHandler(IndividualHandler.TYPE).createNewDialog(null, model).window();
			holder[0].setModal(false);
			holder[0].setVisible(true);
		});
		final JDialog dialog = holder[0];
		SwingUtilities.invokeAndWait(() -> dialog.dispatchEvent(new WindowEvent(dialog, WindowEvent.WINDOW_CLOSING)));
		SwingUtilities.invokeAndWait(() -> {});

		Assertions.assertFalse(dialog.isDisplayable(), "the window X did not close the editor");
		Assertions.assertEquals(records, model.getRecords().size(), "the window X saved something");
	}

	@Test
	void theCommonEventTypesComeFirstAndNothingIsLost(){
		final String[] types = EventReader.typesCommonFirst();

		Assertions.assertEquals(EventReader.TYPES.length, types.length);
		Assertions.assertEquals(EventReader.TYPES.length, new HashSet<>(List.of(types)).size());
		Assertions.assertEquals(EventReader.ENUM_TYPE_BIRTH, types[0]);
		Assertions.assertEquals(new HashSet<>(List.of(EventReader.TYPES)), new HashSet<>(List.of(types)));
		for(final String common : EventReader.COMMON_TYPES)
			Assertions.assertTrue(List.of(EventReader.TYPES).contains(common), common);
	}


	private static String title(final Component c){
		for(Component x = c; x != null; x = x.getParent())
			if(x instanceof JComponent j && j.getBorder() instanceof TitledBorder t)
				return t.getTitle();
		return "?";
	}

	private static void collect(final Container container, final List<JList<?>> lists){
		for(final Component child : container.getComponents()){
			//the carousel of the images is a list too, but it is not one to add to
			if(child instanceof io.github.mtrevisan.familylegacy.ui.components.ImageCarouselPanel)
				continue;
			if(child instanceof JList<?> list)
				lists.add(list);
			if(child instanceof Container nested)
				collect(nested, lists);
		}
	}

}
