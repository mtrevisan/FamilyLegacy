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
package io.github.mtrevisan.familylegacy.ui.helpers;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.JFrame;
import javax.swing.JMenuBar;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.border.Border;
import java.awt.ComponentOrientation;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;


class ComponentOrientationsTest{

	/** What does not mirror with the language: it must not be used in a layout, the logical ones ({@code LINE_START}...) are. */
	private static final Pattern PHYSICAL = Pattern.compile("BorderLayout\\.(WEST|EAST)\\b|FlowLayout\\.(LEFT|RIGHT)\\b"
		+ "|GridBagConstraints\\.(WEST|EAST|NORTHWEST|NORTHEAST|SOUTHWEST|SOUTHEAST)\\b|SwingConstants\\.(LEFT|RIGHT)\\b"
		+ "|\"[^\"]*\\balignx? (left|right)\\b[^\"]*\""
		//the physical words of MigLayout: a column or a component aligned to 'left', a 'gapleft'
		+ "|\"[^\"]*(\\bgapleft\\b|\\bgapright\\b|\\[[^\\]\"]*\\b(left|right)\\b[^\\]\"]*\\])[^\"]*\"");


	@Test
	void languagesWrittenFromRightToLeft(){
		for(final String tag : new String[]{"ar", "he", "fa", "ur", "yi", "ps", "ckb", "pa-Arab"})
			Assertions.assertEquals(ComponentOrientation.RIGHT_TO_LEFT, ComponentOrientations.orientationOf(Locale.forLanguageTag(tag)), tag);
		for(final String tag : new String[]{"en", "it", "de", "ja", "pa", "zh-Hans"})
			Assertions.assertEquals(ComponentOrientation.LEFT_TO_RIGHT, ComponentOrientations.orientationOf(Locale.forLanguageTag(tag)), tag);
	}

	@Test
	void leftToRightIsKeptInsideMirroredWindow(){
		final JPanel root = new JPanel();
		final JPanel map = new JPanel();
		final JPanel insideMap = new JPanel();
		final JPanel other = new JPanel();
		map.add(insideMap);
		root.add(map);
		root.add(other);
		ComponentOrientations.keepLeftToRight(map);

		ComponentOrientations.apply(root, ComponentOrientation.RIGHT_TO_LEFT);

		Assertions.assertEquals(ComponentOrientation.RIGHT_TO_LEFT, root.getComponentOrientation());
		Assertions.assertEquals(ComponentOrientation.RIGHT_TO_LEFT, other.getComponentOrientation());
		Assertions.assertEquals(ComponentOrientation.LEFT_TO_RIGHT, map.getComponentOrientation());
		Assertions.assertEquals(ComponentOrientation.LEFT_TO_RIGHT, insideMap.getComponentOrientation());
	}

	@Test
	void borderMirrors(){
		final Border border = ComponentOrientations.emptyBorder(1, 8, 2, 4);
		final JPanel panel = new JPanel();

		Insets insets = border.getBorderInsets(panel);
		Assertions.assertEquals(8, insets.left);
		Assertions.assertEquals(4, insets.right);

		panel.setComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
		insets = border.getBorderInsets(panel);
		Assertions.assertEquals(4, insets.left);
		Assertions.assertEquals(8, insets.right);
		Assertions.assertEquals(1, insets.top);
		Assertions.assertEquals(2, insets.bottom);
	}

	@Test
	void windowAndLateComponentsAreMirrored() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless());

		final Locale previous = Locale.getDefault();
		try{
			ComponentOrientations.install(Locale.forLanguageTag("ar"));
			Assertions.assertTrue(ComponentOrientations.isRightToLeft());
			final JFrame[] frame = new JFrame[1];
			final JPanel late = new JPanel();
			final JPanel map = new JPanel();
			SwingUtilities.invokeAndWait(() -> {
				frame[0] = new JFrame();
				frame[0].setJMenuBar(new JMenuBar());
				frame[0].setVisible(true);
			});
			SwingUtilities.invokeAndWait(() -> {});
			SwingUtilities.invokeAndWait(() -> {
				ComponentOrientations.keepLeftToRight(map);
				frame[0].getContentPane().add(late);
				frame[0].getContentPane().add(map);
			});
			SwingUtilities.invokeAndWait(() -> {});

			Assertions.assertEquals(ComponentOrientation.RIGHT_TO_LEFT, frame[0].getJMenuBar().getComponentOrientation());
			Assertions.assertEquals(ComponentOrientation.RIGHT_TO_LEFT, late.getComponentOrientation());
			Assertions.assertEquals(ComponentOrientation.LEFT_TO_RIGHT, map.getComponentOrientation());
			SwingUtilities.invokeAndWait(frame[0]::dispose);
		}
		finally{
			Locale.setDefault(previous);
			ComponentOrientations.install(previous);
		}
	}

	@Test
	void gridBagMirrorsInsetsAndAnchors(){
		final JPanel panel = new JPanel(new GridBagLayout());
		final JPanel child = new JPanel();
		child.setPreferredSize(new Dimension(50, 20));
		final GridBagConstraints constraints = new GridBagConstraints();
		constraints.anchor = GridBagConstraints.LINE_START;
		constraints.weightx = 1.;
		constraints.insets = new Insets(0, 30, 0, 0);
		panel.add(child, constraints);
		panel.setSize(300, 40);

		panel.doLayout();
		Assertions.assertEquals(30, child.getX());

		panel.applyComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
		panel.doLayout();
		Assertions.assertEquals(300 - 30 - 50, child.getX());
	}

	@Test
	void helpInEnglishStaysLeftToRightWhateverTheInterfaceIs(){
		Assertions.assertFalse(io.github.mtrevisan.familylegacy.ui.dialogs.help.HelpTopics.pagesAreRightToLeft(Locale.forLanguageTag("ar")));
		Assertions.assertFalse(io.github.mtrevisan.familylegacy.ui.dialogs.help.HelpTopics.pagesAreRightToLeft(Locale.ENGLISH));
	}

	@Test
	void noPhysicalDirectionInLayouts() throws IOException{
		final List<String> found = new ArrayList<>();
		try(final Stream<Path> files = Files.walk(Path.of("..").toAbsolutePath().normalize(), 8)){
			for(final Path file : (Iterable<Path>)files.filter(p -> p.toString().endsWith(".java")
					&& p.toString().replace('\\', '/').contains("/src/main/"))::iterator){
				final List<String> lines = Files.readAllLines(file);
				for(int i = 0; i < lines.size(); i ++)
					if(PHYSICAL.matcher(lines.get(i)).find())
						found.add(file.getFileName() + ":" + (i + 1) + " " + lines.get(i).strip());
			}
		}
		Assertions.assertTrue(found.isEmpty(), "Use LINE_START/LINE_END, LEADING/TRAILING, align leading/trailing: " + found);
	}

}
