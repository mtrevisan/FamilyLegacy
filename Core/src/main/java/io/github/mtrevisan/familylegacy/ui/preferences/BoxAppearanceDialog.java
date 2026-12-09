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
import io.github.mtrevisan.familylegacy.ui.components.projections.common.BoxPanelType;
import io.github.mtrevisan.familylegacy.ui.components.projections.group.GroupPanel;
import io.github.mtrevisan.familylegacy.ui.components.projections.individual.IndividualPanel;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Window;
import java.util.Locale;


/**
 * <b>Settings &gt; Appearance &gt; Boxes...</b>: what a box of the tree shows (the content, the photo, the age, the occupation, the
 * identifier, the sex). The preview has the four kinds of box (an individual and a group, primary and secondary), drawn as they are in the
 * tree, and follows the choices at once. It draws made-up people (see {@link BoxSample}), not the ones of the open file, so that every choice
 * has something to show. OK applies the choice and rebuilds the views; Esc closes the dialog and leaves things as they are.
 */
public final class BoxAppearanceDialog extends JDialog{

	private final JComboBox<String> density = new JComboBox<>();
	private final JCheckBox photo = new JCheckBox(I18N.t("dialog.boxes.photo"));
	private final JCheckBox sexColor = new JCheckBox(I18N.t("dialog.boxes.sex_color"));
	/** The checkboxes of what an individual says: the age, the occupation, the identifier, the sex. */
	private final JCheckBox[] extras = {
		new JCheckBox(I18N.t("dialog.boxes.age")), new JCheckBox(I18N.t("dialog.boxes.occupation")),
		new JCheckBox(I18N.t("dialog.boxes.id")), new JCheckBox(I18N.t("dialog.boxes.sex"))};
	/** What the checkboxes were set to by the user, restored when the content goes back to the standard one. */
	private final boolean[] remembered = new boolean[extras.length];

	private final IndividualPanel individualPrimary;
	private final IndividualPanel individualSecondary;
	private final GroupPanel groupPrimary;
	private final GroupPanel groupSecondary;


	BoxAppearanceDialog(final Window owner){
		super(owner, I18N.t("dialog.boxes.title"), ModalityType.APPLICATION_MODAL);

		final BoxAppearance current = BoxAppearance.current();
		for(final BoxAppearance.Density value : BoxAppearance.Density.values())
			density.addItem(I18N.t("dialog.boxes.density." + value.name().toLowerCase(Locale.ROOT)));
		density.setSelectedIndex(current.density().ordinal());
		photo.setSelected(current.photo());
		sexColor.setSelected(current.sexColor());
		remembered[0] = current.age();
		remembered[1] = current.occupation();
		remembered[2] = current.id();
		remembered[3] = current.sex();
		updateEnabled();

		final BoxSample sample = new BoxSample();
		individualPrimary = IndividualPanel.create(BoxPanelType.PRIMARY, sample.model())
			.withAppearance(current)
			.withIndividualData(sample.individual(true));
		individualSecondary = IndividualPanel.create(BoxPanelType.SECONDARY, sample.model())
			.withAppearance(current)
			.withIndividualData(sample.individual(false));
		groupPrimary = GroupPanel.create(BoxPanelType.PRIMARY, sample.model())
			.withAppearance(current)
			.withGroupData(sample.group());
		groupSecondary = GroupPanel.create(BoxPanelType.SECONDARY, sample.model())
			.withAppearance(current)
			.withGroupData(sample.group());

		density.addActionListener(e -> {
			updateEnabled();
			updatePreview();
		});
		photo.addActionListener(e -> updatePreview());
		sexColor.addActionListener(e -> updatePreview());
		for(int i = 0; i < extras.length; i ++){
			final int index = i;
			extras[i].addActionListener(e -> {
				remembered[index] = extras[index].isSelected();
				updatePreview();
			});
		}

		final JPanel options = new JPanel(new MigLayout("wrap 1,ins 0", "[]", "[]4[]10[]0[]0[]0[]0[]0[]"));
		options.add(new JLabel(I18N.t("dialog.boxes.density")));
		options.add(density);
		options.add(photo);
		options.add(sexColor);
		for(final JCheckBox extra : extras)
			options.add(extra);

		final JPanel preview = new JPanel(new MigLayout("wrap 3,ins 0", "[]12[]12[]", "[]6[]12[]"));
		preview.add(new JLabel());
		preview.add(new JLabel(I18N.t("dialog.boxes.primary")));
		preview.add(new JLabel(I18N.t("dialog.boxes.secondary")));
		preview.add(new JLabel(I18N.t("dialog.boxes.individual")), "aligny center");
		preview.add(individualPrimary);
		preview.add(individualSecondary, "aligny top");
		preview.add(new JLabel(I18N.t("dialog.boxes.group")), "aligny center");
		preview.add(groupPrimary);
		preview.add(groupSecondary, "aligny top");

		final JPanel center = new JPanel(new MigLayout("ins 0", "[]20[]", "[top]"));
		center.setBorder(BorderFactory.createEmptyBorder(10, 10, 4, 10));
		center.add(options);
		center.add(preview);

		add(center, BorderLayout.CENTER);
		add(GUIHelper.createButtonPanel(this, this::accept, this::dispose), BorderLayout.SOUTH);
		pack();
		setLocationRelativeTo(owner);
		updatePreview();
	}


	/** @param owner	The window the dialog belongs to. */
	public static void show(final Window owner){
		new BoxAppearanceDialog(owner).setVisible(true);
	}


	/** Under the compact content the extras are not shown, under the detailed one they always are. */
	private void updateEnabled(){
		final BoxAppearance.Density chosen = BoxAppearance.Density.values()[density.getSelectedIndex()];
		final boolean standard = (chosen == BoxAppearance.Density.STANDARD);
		for(int i = 0; i < extras.length; i ++){
			extras[i].setEnabled(standard);
			extras[i].setSelected(standard? remembered[i]: chosen == BoxAppearance.Density.DETAILED);
		}
	}

	private BoxAppearance chosen(){
		return new BoxAppearance(BoxAppearance.Density.values()[density.getSelectedIndex()], photo.isSelected(), remembered[1], remembered[0],
			remembered[2], remembered[3], sexColor.isSelected());
	}

	private void updatePreview(){
		final BoxAppearance appearance = chosen();
		individualPrimary.withAppearance(appearance);
		individualSecondary.withAppearance(appearance);
		groupPrimary.withAppearance(appearance);
		groupSecondary.withAppearance(appearance);
		pack();
	}

	private void accept(){
		BoxAppearance.set(chosen());
		dispose();
	}

}
