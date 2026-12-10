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
import io.github.mtrevisan.familylegacy.colors.ColorRole;
import io.github.mtrevisan.familylegacy.colors.ColorTheme;
import io.github.mtrevisan.familylegacy.colors.ColorVisionDeficiency;
import io.github.mtrevisan.familylegacy.colors.CustomColors;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.ThemeColors;
import net.miginfocom.swing.MigLayout;
import org.apache.commons.lang3.StringUtils;

import javax.swing.BorderFactory;
import javax.swing.JColorChooser;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;


/**
 * <b>Settings &gt; Appearance &gt; Colours &gt; Custom Colours...</b>: the user picks each colour that means something (the states, the
 * bars of the timelines, the boxes of the charts, the colours of the roles of a membership). The dialog can start from one of the sets of
 * the application, shows the colours as they are seen with a colour deficiency (the real colours are the ones that are saved) and lists what
 * is wrong with the set: colours of the same kind that look alike, texts that cannot be read on their background (see {@link ColorChecks}).
 * A set with problems can be saved all the same: the choice is the user's. OK keeps the colours; Esc closes the dialog and leaves things as
 * they are.
 */
public final class ColorThemeDialog extends JDialog{

	private static final int MAX_PROBLEMS_SHOWN = 10;
	private static final Dimension SWATCH_SIZE = new Dimension(64, 28);

	private static final ColorTheme[] BASES = {ColorTheme.STANDARD, ColorTheme.RED_GREEN, ColorTheme.BLUE_YELLOW};

	private final CustomColors colors;
	private final List<Swatch> swatches = new ArrayList<>();
	private final JColorChooser chooser = new JColorChooser();
	private final JComboBox<String> base = new JComboBox<>();
	private final JComboBox<String> view = new JComboBox<>();
	private final JTextArea problems = new JTextArea(7, 56);

	private Swatch selected;
	/** Set while the chooser is moved to the colour of a swatch: the change is not the user's. */
	private boolean updating;
	private boolean accepted;


	ColorThemeDialog(final Window owner, final CustomColors start){
		super(owner, I18N.t("dialog.colors.title"), ModalityType.APPLICATION_MODAL);

		colors = start.copy();

		for(final ColorTheme theme : BASES)
			base.addItem(I18N.t("menu.appearance.colors." + theme.name().toLowerCase(Locale.ROOT)));
		view.addItem(I18N.t("dialog.colors.view.normal"));
		for(final ColorVisionDeficiency deficiency : ColorVisionDeficiency.values())
			view.addItem(I18N.t("dialog.colors.view." + deficiency.name().toLowerCase(Locale.ROOT)));
		view.setToolTipText(I18N.t("dialog.colors.view.tooltip"));
		view.addActionListener(e -> refresh());

		//choosing a set copies its colours into the custom one at once (no button to press after the choice)
		base.setToolTipText(I18N.t("dialog.colors.load.tooltip"));
		//(the first entry is a reminder, not a set: it is the one shown at first, so that every set, Standard too, can be picked)
		base.insertItemAt(I18N.t("dialog.colors.base.choose"), 0);
		base.setSelectedIndex(0);
		base.addActionListener(e -> {
			if(base.getSelectedIndex() < 1)
				return;
			colors.assign(CustomColors.from(BASES[base.getSelectedIndex() - 1]));
			select(selected);
		});

		final JPanel top = new JPanel(new MigLayout("ins 0", "[]6[]24[]6[]", "[]"));
		top.add(new JLabel(I18N.t("dialog.colors.base")));
		top.add(base);
		top.add(new JLabel(I18N.t("dialog.colors.view")));
		top.add(view);

		//the colours go in sections, one for each group of colours that are shown together
		final JPanel grid = new JPanel(new MigLayout("wrap 3,ins 0,gapy 4", "[]12[]4[]", "[]"));
		grid.add(new JLabel());
		grid.add(new JLabel(I18N.t("dialog.colors.light")));
		grid.add(new JLabel(I18N.t("dialog.colors.dark")));
		for(final ColorChecks.Group group : ColorChecks.Group.values()){
			final String title = I18N.t("dialog.colors.group." + group.name().toLowerCase(Locale.ROOT));
			final JLabel heading = new JLabel(title);
			heading.setFont(heading.getFont().deriveFont(Font.BOLD));
			grid.add(heading, "span 3,gaptop 8");
			if(group == ColorChecks.Group.ROLES){
				final JPanel memberships = new JPanel(new MigLayout("wrap 6,ins 0,gap 4", "[]", "[]"));
				for(int i = 0; i < ColorTheme.CATEGORICAL_COUNT; i ++)
					memberships.add(addSwatch(new Swatch(null, false, i)));
				grid.add(memberships, "span 3");
				continue;
			}

			for(final ColorRole role : ColorChecks.rolesOf(group)){
				grid.add(new JLabel(I18N.t("dialog.colors.role." + role.name().toLowerCase(Locale.ROOT))));
				grid.add(addSwatch(new Swatch(role, false, -1)));
				if(role.hasDarkValue())
					grid.add(addSwatch(new Swatch(role, true, -1)));
				else
					grid.add(new JLabel());
			}
		}

		final JScrollPane left = new JScrollPane(grid, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		left.setBorder(BorderFactory.createEmptyBorder());
		left.getVerticalScrollBar().setUnitIncrement(24);
		left.setPreferredSize(new Dimension(grid.getPreferredSize().width + 24, 470));

		chooser.setPreviewPanel(new JPanel());
		chooser.getSelectionModel().addChangeListener(e -> {
			if(!updating && selected != null){
				selected.set(chooser.getColor().getRGB());
				refresh();
			}
		});

		problems.setEditable(false);
		problems.setLineWrap(true);
		problems.setWrapStyleWord(true);
		problems.setFont(ThemeColors.monospaced());
		final JScrollPane problemsPane = new JScrollPane(problems);
		problemsPane.setBorder(BorderFactory.createTitledBorder(I18N.t("dialog.colors.problems")));

		final JLabel hint = new JLabel(I18N.t("dialog.colors.hint"));
		hint.setForeground(ThemeColors.muted());

		final JPanel center = new JPanel(new MigLayout("ins 10,wrap 2", "[]20[grow,fill]", "[]10[top]8[]"));
		center.add(top, "span 2");
		center.add(left);
		center.add(chooser);
		center.add(problemsPane, "span 2,growx");
		center.add(hint, "span 2");

		add(center, BorderLayout.CENTER);
		add(GUIHelper.createButtonPanel(this, this::accept, this::dispose), BorderLayout.SOUTH);
		select(swatches.getFirst());
		pack();
		setLocationRelativeTo(owner);
	}


	/**
	 * @param owner	The window the dialog belongs to.
	 * @param start	The colours to start from.
	 * @return	The colours the user made, {@code null} if the dialog was closed with Esc.
	 */
	public static CustomColors show(final Window owner, final CustomColors start){
		final ColorThemeDialog dialog = new ColorThemeDialog(owner, start);
		dialog.setVisible(true);
		return (dialog.accepted? dialog.colors: null);
	}


	private Swatch addSwatch(final Swatch swatch){
		swatches.add(swatch);
		return swatch;
	}

	private void select(final Swatch swatch){
		selected = swatch;
		updating = true;
		chooser.setColor(new Color(swatch.rgb()));
		updating = false;
		refresh();
	}

	/** @return	The deficiency the colours are shown with, {@code null} for normal vision. */
	private ColorVisionDeficiency seenAs(){
		final int index = view.getSelectedIndex();
		return (index <= 0? null: ColorVisionDeficiency.values()[index - 1]);
	}

	private void refresh(){
		for(final Swatch swatch : swatches)
			swatch.repaint();

		final ColorVisionDeficiency deficiency = seenAs();
		final List<ColorChecks.Problem> found = ColorChecks.check(colors, (deficiency == null? List.of(): List.of(deficiency)));
		if(found.isEmpty()){
			problems.setText(I18N.t("dialog.colors.no_problems"));
			problems.setCaretPosition(0);
			return;
		}

		final StringBuilder text = new StringBuilder();
		for(int i = 0; i < Math.min(found.size(), MAX_PROBLEMS_SHOWN); i ++)
			text.append(describe(found.get(i))).append('\n');
		if(found.size() > MAX_PROBLEMS_SHOWN)
			text.append(I18N.tf("dialog.colors.problem.more", found.size() - MAX_PROBLEMS_SHOWN));
		problems.setText(text.toString().stripTrailing());
		problems.setCaretPosition(0);
	}

	private static String describe(final ColorChecks.Problem problem){
		final String group = I18N.t("dialog.colors.group." + problem.group().name().toLowerCase(Locale.ROOT));
		final String value = String.valueOf(Math.round(problem.value() * 10.) / 10.);
		if(problem.kind() == ColorChecks.Kind.UNREADABLE)
			return I18N.tf("dialog.colors.problem.unreadable", group, itemName(problem.first()),
				I18N.t(problem.dark()? "dialog.colors.dark": "dialog.colors.light").toLowerCase(Locale.ROOT), value,
				String.valueOf(ColorChecks.READABLE));

		final String seen = (problem.deficiency() == null? I18N.t("dialog.colors.view.normal")
			: I18N.t("dialog.colors.view." + problem.deficiency().name().toLowerCase(Locale.ROOT)));
		return I18N.tf("dialog.colors.problem.too_close", group, itemName(problem.first()), itemName(problem.second()), seen, value);
	}

	private static String itemName(final String name){
		if(name.startsWith("ROLE_"))
			return I18N.tf("dialog.colors.membership_role", StringUtils.removeStart(name, "ROLE_"));
		return I18N.t("dialog.colors.role." + name.toLowerCase(Locale.ROOT));
	}

	private void accept(){
		accepted = true;
		dispose();
	}


	/** A colour of the set: a button that shows it (as seen with the deficiency chosen) and selects it to be changed in the chooser. */
	private final class Swatch extends JComponent{

		private final ColorRole role;
		private final boolean dark;
		private final int index;


		/**
		 * @param role	The role, {@code null} for the colour of a free label.
		 * @param dark	Whether it is the colour for a dark background.
		 * @param index	Which free label (when the role is {@code null}).
		 */
		Swatch(final ColorRole role, final boolean dark, final int index){
			this.role = role;
			this.dark = dark;
			this.index = index;
			setPreferredSize(SWATCH_SIZE);
			setFocusable(true);
			setToolTipText(I18N.t("dialog.colors.swatch.tooltip"));
			addMouseListener(new MouseAdapter(){
				@Override
				public void mousePressed(final MouseEvent e){
					requestFocusInWindow();
					select(Swatch.this);
				}
			});
			addKeyListener(new KeyAdapter(){
				@Override
				public void keyPressed(final KeyEvent e){
					if(e.getKeyCode() == KeyEvent.VK_SPACE || e.getKeyCode() == KeyEvent.VK_ENTER)
						select(Swatch.this);
				}
			});
		}


		int rgb(){
			return (role != null? colors.rgb(role, dark): colors.categorical(index));
		}

		void set(final int rgb){
			if(role != null)
				colors.set(role, dark, rgb);
			else
				colors.setCategorical(index, rgb);
		}

		/** A text colour is shown as a text on its background, a fill as a filled box. */
		private boolean isText(){
			return (role != null && role.isText());
		}

		@Override
		protected void paintComponent(final Graphics g){
			final Graphics2D g2 = (Graphics2D)g.create();
			try{
				g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				final ColorVisionDeficiency deficiency = seenAs();
				final int seen = (deficiency == null? rgb(): deficiency.simulate(rgb()));
				final int width = getWidth();
				final int height = getHeight();
				if(isText()){
					g2.setColor(new Color(dark? ColorChecks.DARK_BACKGROUND: ColorChecks.LIGHT_BACKGROUND));
					g2.fillRoundRect(0, 0, width - 1, height - 1, 6, 6);
					g2.setColor(new Color(seen));
					g2.setFont(getFont().deriveFont(Font.BOLD, getFont().getSize2D() + 2.f));
					final String sample = I18N.t("dialog.colors.sample");
					g2.drawString(sample, (width - g2.getFontMetrics().stringWidth(sample)) / 2,
						(height + g2.getFontMetrics().getAscent() - g2.getFontMetrics().getDescent()) / 2);
				}
				else{
					g2.setColor(new Color(seen));
					g2.fillRoundRect(0, 0, width - 1, height - 1, 6, 6);
				}
				final boolean isSelected = (selected == this);
				g2.setColor(isSelected? ThemeColors.link(): ThemeColors.border());
				g2.setStroke(new BasicStroke(isSelected? 3.f: 1.f));
				g2.drawRoundRect(isSelected? 1: 0, isSelected? 1: 0, width - (isSelected? 3: 1), height - (isSelected? 3: 1), 6, 6);
			}
			finally{
				g2.dispose();
			}
		}

	}

}
