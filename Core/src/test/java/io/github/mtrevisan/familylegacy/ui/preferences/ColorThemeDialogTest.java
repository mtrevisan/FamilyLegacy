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
package io.github.mtrevisan.familylegacy.ui.preferences;

import io.github.mtrevisan.familylegacy.colors.ColorChecks;
import io.github.mtrevisan.familylegacy.colors.ColorPalette;
import io.github.mtrevisan.familylegacy.colors.ColorRole;
import io.github.mtrevisan.familylegacy.colors.ColorTheme;
import io.github.mtrevisan.familylegacy.colors.CustomColors;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.ui.helpers.ThemeColors;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import javax.swing.JColorChooser;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;


/** The dialog of the custom colours lists what is wrong with the set as the user changes it, and for the deficiency that is chosen. */
@ExtendWith(StaticStateExtension.class)
class ColorThemeDialogTest{

	private static <T extends Component> List<T> all(final Container container, final Class<T> type){
		final List<T> found = new ArrayList<>();
		for(final Component child : container.getComponents()){
			if(type.isInstance(child))
				found.add(type.cast(child));
			if(child instanceof Container nested)
				found.addAll(all(nested, type));
		}
		return found;
	}


	@Test
	void everyRoleAndGroupHasALabel(){
		for(final ColorRole role : ColorRole.values()){
			final String key = "dialog.colors.role." + role.name().toLowerCase(Locale.ROOT);
			Assertions.assertNotEquals(key, I18N.t(key), "no label for " + role);
		}
		for(final ColorChecks.Group group : ColorChecks.Group.values()){
			final String key = "dialog.colors.group." + group.name().toLowerCase(Locale.ROOT);
			Assertions.assertNotEquals(key, I18N.t(key), "no label for " + group);
		}
	}

	@Test
	void aFreeLabelIsGivenTheColourOfTheSetInUseExceptInTheStandardSet(){
		try{
			ColorPalette.use(ColorTheme.STANDARD);
			Assertions.assertEquals(Color.PINK, ThemeColors.label(7, () -> Color.PINK));

			ColorPalette.use(ColorTheme.RED_GREEN);
			Assertions.assertEquals(new Color(ColorTheme.RED_GREEN.categorical(7)), ThemeColors.label(7, () -> Color.PINK));
			Assertions.assertEquals(ThemeColors.label(7, () -> Color.PINK), ThemeColors.label(7 + ColorTheme.CATEGORICAL_COUNT, () -> Color.PINK));
		}
		finally{
			ColorPalette.use(ColorTheme.STANDARD);
		}
	}

	@Test
	void theCheckFollowsTheColoursAndTheViewChosen() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless());

		final JDialog[] dialog = new JDialog[1];
		SwingUtilities.invokeAndWait(() -> {
			dialog[0] = new ColorThemeDialog(null, CustomColors.from(ColorTheme.RED_GREEN));
			dialog[0].setModalityType(java.awt.Dialog.ModalityType.MODELESS);
			dialog[0].setVisible(true);
		});
		try{
			SwingUtilities.invokeAndWait(() -> {
				final JTextArea problems = all(dialog[0], JTextArea.class).getFirst();
				final JColorChooser chooser = all(dialog[0], JColorChooser.class).getFirst();

				//the set for red-green blindness has no two states that look alike, whatever the view
				final List<JComboBox> combos = all(dialog[0], JComboBox.class);
				final JComboBox<?> view = combos.get(1);
				view.setSelectedIndex(2);
				Assertions.assertFalse(problems.getText().contains(I18N.t("dialog.colors.group.states") + ":"), problems.getText());

				//the first colour is the one of what is valid: make it the same as the one of what is doubtful
				chooser.setColor(new Color(0x8F6000));
				final String text = problems.getText();
				Assertions.assertTrue(text.contains(I18N.t("dialog.colors.role.ok")) && text.contains(I18N.t("dialog.colors.role.warning"))
					&& text.contains(I18N.t("dialog.colors.group.states")), text);
			});
		}
		finally{
			SwingUtilities.invokeAndWait(dialog[0]::dispose);
		}
	}

}
