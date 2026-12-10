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

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagLayout;


/**
 * What the views show while the file has nobody in it: what to do first, as a few buttons (the first person, a whole family in one go,
 * data from another program) and the guided tour. It goes away by itself when the first individual exists.
 * <p>
 * The buttons only start what the menus already offer ({@link FamilyLegacyFrame#runMenuItem(String)}): nothing is done twice.
 */
final class StartPage extends JPanel{

	static final String NAME = "startPage";

	private static final int GAP = 10;
	private static final int WIDTH = 460;


	/**
	 * @param addPerson	what the first button does (creates the first individual).
	 * @param quickEntry	what the second button does (a person with the family).
	 * @param importData	what the third button does (data from another program).
	 * @param tour	what the link to the guided tour does.
	 */
	StartPage(final Runnable addPerson, final Runnable quickEntry, final Runnable importData, final Runnable tour){
		super(new GridBagLayout());
		setName(NAME);

		final JPanel column = new JPanel();
		column.setOpaque(false);
		column.setLayout(new BoxLayout(column, BoxLayout.PAGE_AXIS));

		final JLabel title = new JLabel(I18N.t("startpage.title"));
		title.setFont(title.getFont().deriveFont(Font.BOLD, title.getFont().getSize2D() + 8.f));
		column.add(aligned(title));
		column.add(Box.createVerticalStrut(GAP));
		column.add(aligned(new JLabel(I18N.t("startpage.intro"))));
		column.add(Box.createVerticalStrut(2 * GAP));

		column.add(action("startpage.add.person", addPerson));
		column.add(Box.createVerticalStrut(GAP));
		column.add(action("startpage.quick.entry", quickEntry));
		column.add(Box.createVerticalStrut(GAP));
		column.add(action("startpage.import", importData));
		column.add(Box.createVerticalStrut(2 * GAP));

		final JLabel hint = new JLabel(I18N.t("startpage.hint"));
		hint.setEnabled(false);
		column.add(aligned(hint));
		column.add(Box.createVerticalStrut(GAP));
		final JButton tourButton = new JButton(I18N.t("startpage.tour"));
		tourButton.setName("startPageTour");
		tourButton.addActionListener(e -> tour.run());
		column.add(aligned(tourButton));

		add(column);
	}


	/** One of the three buttons: a title, and under it what it does. */
	private static JComponent action(final String key, final Runnable action){
		final JButton button = new JButton(I18N.t(key));
		button.setName(key);
		button.setToolTipText(I18N.t(key + ".tooltip"));
		button.setFont(button.getFont().deriveFont(Font.BOLD, button.getFont().getSize2D() + 2.f));
		button.setMaximumSize(new Dimension(WIDTH, button.getPreferredSize().height + 2 * GAP));
		button.setPreferredSize(new Dimension(WIDTH, button.getPreferredSize().height + 2 * GAP));
		button.addActionListener(e -> action.run());

		final JLabel description = new JLabel(I18N.t(key + ".text"));
		description.setEnabled(false);

		final JPanel panel = new JPanel();
		panel.setOpaque(false);
		panel.setLayout(new BoxLayout(panel, BoxLayout.PAGE_AXIS));
		panel.add(aligned(button));
		panel.add(Box.createVerticalStrut(2));
		panel.add(aligned(description));
		return panel;
	}

	private static <T extends JComponent> T aligned(final T component){
		component.setAlignmentX(Component.CENTER_ALIGNMENT);
		return component;
	}

}
