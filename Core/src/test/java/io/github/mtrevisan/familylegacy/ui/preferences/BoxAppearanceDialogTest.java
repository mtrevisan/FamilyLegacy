/**
 * Copyright (c) 2020-2022 Mauro Trevisan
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

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.preferences.BoxAppearance;
import io.github.mtrevisan.familylegacy.ui.components.projections.group.GroupPanel;
import io.github.mtrevisan.familylegacy.ui.components.projections.individual.IndividualPanel;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;


/** The dialog of what a box shows has the four previews and the choices, and the choices depend on the content. */
class BoxAppearanceDialogTest{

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


	/** @return	The colour of the box near its top-left corner, inside the border. */
	private static Color topColor(final Component box){
		final BufferedImage image = new BufferedImage(box.getWidth(), box.getHeight(), BufferedImage.TYPE_INT_RGB);
		final Graphics2D g = image.createGraphics();
		box.paint(g);
		g.dispose();
		return new Color(image.getRGB(box.getWidth() / 2, 4));
	}

	private static boolean isGrey(final Color color){
		return (Math.abs(color.getRed() - color.getBlue()) < 8 && Math.abs(color.getRed() - color.getGreen()) < 8);
	}

	private static List<String> texts(final Container container){
		final List<String> texts = new ArrayList<>();
		for(final JLabel label : all(container, JLabel.class))
			if(label.isVisible() && label.getText() != null && !label.getText().isEmpty())
				texts.add(label.getText());
		return texts;
	}


	@Test
	void theDialogHasTheFourPreviewsAndTheChoicesFollowTheContent() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless());

		final JDialog[] dialog = new JDialog[1];
		SwingUtilities.invokeAndWait(() -> {
			dialog[0] = new BoxAppearanceDialog(null);
			dialog[0].setModalityType(java.awt.Dialog.ModalityType.MODELESS);
			dialog[0].setVisible(true);
		});
		try{
			for(int i = 0; i < 3; i ++)
				SwingUtilities.invokeAndWait(() -> {});

			SwingUtilities.invokeAndWait(() -> {
				Assertions.assertEquals(2, all(dialog[0], IndividualPanel.class).size());
				Assertions.assertEquals(2, all(dialog[0], GroupPanel.class).size());

				@SuppressWarnings("unchecked")
				final JComboBox<String> density = all(dialog[0], JComboBox.class).getFirst();
				final List<JCheckBox> checks = all(dialog[0], JCheckBox.class);
				//the photo, the colour of the sex, the age, the occupation, the identifier, the sex
				Assertions.assertEquals(6, checks.size());

				density.setSelectedIndex(BoxAppearance.Density.DETAILED.ordinal());
				for(int i = 2; i < checks.size(); i ++){
					Assertions.assertFalse(checks.get(i).isEnabled());
					Assertions.assertTrue(checks.get(i).isSelected());
				}

				density.setSelectedIndex(BoxAppearance.Density.COMPACT.ordinal());
				for(int i = 2; i < checks.size(); i ++){
					Assertions.assertFalse(checks.get(i).isEnabled());
					Assertions.assertFalse(checks.get(i).isSelected());
				}

				density.setSelectedIndex(BoxAppearance.Density.STANDARD.ordinal());
				for(int i = 2; i < checks.size(); i ++)
					Assertions.assertTrue(checks.get(i).isEnabled());
			});

			//every choice changes the boxes of the preview, whatever the open file has: the sample has what each of them shows
			SwingUtilities.invokeAndWait(() -> {
				final List<JCheckBox> checks = all(dialog[0], JCheckBox.class);
				final IndividualPanel primary = all(dialog[0], IndividualPanel.class).getFirst();
				final String occupation = I18N.t("text.box.sample.occupation1");
				for(int i = 2; i < checks.size(); i ++)
					if(checks.get(i).isSelected())
						checks.get(i).doClick();
				Assertions.assertFalse(texts(primary).contains(occupation + " +1"), texts(primary).toString());
				Assertions.assertFalse(texts(primary).stream().anyMatch(text -> text.contains("I1")), texts(primary).toString());

				//the occupation, the identifier and the sex, one at a time
				checks.get(3).doClick();
				Assertions.assertTrue(texts(primary).contains(occupation + " +1"), texts(primary).toString());
				checks.get(4).doClick();
				Assertions.assertTrue(texts(primary).stream().anyMatch(text -> text.contains("I1")), texts(primary).toString());
				checks.get(5).doClick();
				Assertions.assertTrue(texts(primary).stream().anyMatch(text -> text.contains("\u2642")), texts(primary).toString());
				//the age (with the dates) comes on and off
				Assertions.assertFalse(texts(primary).stream().anyMatch(text -> text.contains("(")), texts(primary).toString());
				checks.get(2).doClick();
				Assertions.assertTrue(texts(primary).stream().anyMatch(text -> text.contains("(70")), texts(primary).toString());
			});

			//the colour of the sex: blue for the man, pink for the woman, and the groups stay grey
			SwingUtilities.invokeAndWait(() -> {
				final List<JCheckBox> checks = all(dialog[0], JCheckBox.class);
				final List<IndividualPanel> individuals = all(dialog[0], IndividualPanel.class);
				final GroupPanel group = all(dialog[0], GroupPanel.class).getFirst();
				//whatever the preferences of the user are
				if(checks.get(1).isSelected())
					checks.get(1).doClick();
				Assertions.assertTrue(isGrey(topColor(individuals.get(0))));
				checks.get(1).doClick();
				final Color man = topColor(individuals.get(0));
				final Color woman = topColor(individuals.get(1));
				Assertions.assertTrue(man.getBlue() > man.getRed() + 15, man.toString());
				Assertions.assertTrue(woman.getRed() > woman.getGreen() + 15, woman.toString());
				Assertions.assertTrue(isGrey(topColor(group)));
			});

			final String dir = System.getenv("BOX_IMAGES");
			if(dir != null)
				SwingUtilities.invokeAndWait(() -> {
					final Container content = dialog[0].getContentPane();
					final BufferedImage image = new BufferedImage(content.getWidth(), content.getHeight(), BufferedImage.TYPE_INT_RGB);
					final Graphics2D g = image.createGraphics();
					content.paint(g);
					g.dispose();
					try{
						ImageIO.write(image, "png", new File(dir, "dialog.png"));
					}
					catch(final IOException e){
						throw new UncheckedIOException(e);
					}
				});
		}
		finally{
			SwingUtilities.invokeAndWait(() -> dialog[0].dispose());
		}
	}

}
