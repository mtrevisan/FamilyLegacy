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
package io.github.mtrevisan.familylegacy.ui.components.dates;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.ui.bindings.BoundComboBox;
import io.github.mtrevisan.familylegacy.ui.components.lists.EntityListPanel;
import io.github.mtrevisan.familylegacy.ui.handlers.CulturalNormHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import org.apache.commons.lang3.StringUtils;

import javax.swing.BorderFactory;
import javax.swing.JCheckBox;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.Window;
import java.time.Duration;
import java.time.Period;
import java.time.format.DateTimeParseException;


/**
 * Panel for editing the APPROXIMATE structure of a date.
 * <p>
 * Structure:
 * <pre>
 * struct Approximate {
 *   basis?: enum {
 *     stated,
 *     calculated,
 *     conventional,
 *     unspecified
 *   }
 *   cultural_norm*: Xref&lt;CulturalNormRecord&gt;
 *   margin?: Duration
 *   require if basis == conventional: cultural_norm
 * }
 * </pre>
 */
public class ApproximatePanel extends JPanel{

	private String path;

	private final JCheckBox approximateCheck = new JCheckBox(I18N.tf("dialog.date.approximate"));
	private BoundComboBox<String> basisCombo;
	private final EntityListPanel culturalNormPanel;
	private final JTextField marginField = new JTextField(null);
	/** Basis, cultural norms and margin: visible only if the date is approximate. */
	private JPanel detailsPanel;


	public ApproximatePanel(String path, Window parent, FLEFModel model){
		this.path = path;

		culturalNormPanel = EntityListPanel.createForEntityReference(DateReader.TAG_CULTURAL_NORM, parent, I18N.tf("dialog.name.cultural.norms"),
			model, CulturalNormHandler.class);


		initComponents();
	}


	private void initComponents(){
		setLayout(GUIHelper.createLabelFieldLayout(0, "[]5[]"));
		setBorder(BorderFactory.createEmptyBorder(5, 0, 5, 0));

		GUIHelper.addComponent(this, approximateCheck);

		// the details are shown only when the date is approximate (progressive disclosure)
		final JPanel detailsPanel = GUIHelper.createLabelFieldPanel(0, "[]5[]5[]");

		// basis
		basisCombo = new BoundComboBox<>(DateReader.TAG_BASIS, GUIHelper.fillCombo(DateReader.BASES, null));
		basisCombo.setI18NPrefix("enum.date.basis");
		GUIHelper.addLabeledComponent(detailsPanel, I18N.l("dialog.date.basis"), basisCombo);

		// cultural norm
		GUIHelper.addComponent(detailsPanel, culturalNormPanel);

		// margin
		GUIHelper.addLabeledComponent(detailsPanel, I18N.l("dialog.date.margin"), marginField);
		marginField.setToolTipText(I18N.t("dialog.date.margin.tooltip"));

		this.detailsPanel = detailsPanel;
		add(detailsPanel, "span 2,growx");

		approximateCheck.addActionListener(e -> updateEnabled());
		basisCombo.addActionListener(e -> updateEnabled());

		updateEnabled();
	}

	private void updateEnabled(){
		final boolean enabled = approximateCheck.isSelected();
		basisCombo.setEnabled(enabled);
		marginField.setEnabled(enabled);
		//the protocol allows the cultural norms only to justify a conventional basis
		final boolean normsShown = (enabled && isConventional());
		final boolean normsChanged = (culturalNormPanel.isVisible() != normsShown);
		culturalNormPanel.setVisible(normsShown);

		if(detailsPanel.isVisible() != enabled || normsChanged){
			detailsPanel.setVisible(enabled);

			revalidate();
			final Window window = SwingUtilities.getWindowAncestor(this);
			//the dialog grows or shrinks with the details
			if(window != null && window.isShowing())
				window.pack();
		}
	}

	private boolean isConventional(){
		return DateReader.ENUM_BASIS_CONVENTIONAL.equals(basisCombo.getSelectedItem());
	}

	/** @return	Whether the cultural norms are shown: only a conventional basis can have them. */
	boolean isCulturalNormsVisible(){
		return culturalNormPanel.isVisible();
	}

	/** @return	Whether the details (basis, cultural norms, margin) are shown. */
	boolean isDetailsVisible(){
		return detailsPanel.isVisible();
	}

	public void setPath(final String path){
		this.path = path;
	}

	public void loadFromRecord(final FLEFRecord record){
		clear();

		final FLEFRecord approxRecord = FLEFRecordHelper.findChild(record, path);
		if(approxRecord == null)
			return;

		approximateCheck.setSelected(true);

		final String basis = DateReader.extractBasis(approxRecord);
		basisCombo.setSelectedItem(StringUtils.defaultString(basis));

		culturalNormPanel.load(approxRecord);

		String margin = DateReader.extractMargin(approxRecord);
		marginField.setText(margin);

		updateEnabled();
	}

	/**
	 * Marks the date as approximate, replacing what was there (a cultural norm is dropped).
	 *
	 * @param basis	the basis of the approximation (one of {@link DateReader#BASES})
	 * @param margin	the margin, as an ISO 8601 duration, or {@code null}
	 */
	public void set(final String basis, final String margin){
		clear();

		approximateCheck.setSelected(true);
		basisCombo.setSelectedItem(StringUtils.defaultString(basis));
		marginField.setText(StringUtils.defaultString(margin));

		updateEnabled();
	}

	/**
	 * Saves the approximate data into an APPROXIMATE child of the given parent record.
	 * If the checkbox is not selected, it does nothing.
	 *
	 * @param parent	the parent record (e.g., VALUE, NOT_BEFORE, etc.)
	 */
	public void saveToRecord(final FLEFRecord parent){
		if(!approximateCheck.isSelected())
			return;

		// Create an APPROXIMATE node as a child of parent
		final FLEFRecord approx = FLEFRecord.createChildWithTag(path);

		final String basis = (String)basisCombo.getSelectedItem();
		if(StringUtils.isNotEmpty(basis))
			FLEFRecordHelper.updateChildValue(approx, DateReader.TAG_BASIS, basis);

		if(isConventional())
			culturalNormPanel.save(approx);

		final String margin = marginField.getText()
			.trim();
		if(!margin.isEmpty())
			FLEFRecordHelper.updateChildValue(approx, DateReader.TAG_MARGIN, margin);

		parent.addChild(approx);
	}

	public void clear(){
		approximateCheck.setSelected(false);
		basisCombo.setSelectedIndex(0);
		culturalNormPanel.clear();
		marginField.setText(StringUtils.EMPTY);

		updateEnabled();
	}

	public boolean hasData(){
		return approximateCheck.isSelected();
	}

	public boolean validateData(){
		if(approximateCheck.isSelected()){
			if(isConventional() && culturalNormPanel.isEmpty()){
				MessageDialogs.show(this,
					I18N.tf("validation.required_when_is", I18N.t("dialog.name.cultural.norms"),
						I18N.t("dialog.date.basis"), I18N.t("enum.date.basis.conventional")),
					I18N.t("validation.title"), JOptionPane.ERROR_MESSAGE);

				return false;
			}

			final String margin = marginField.getText().trim();
			if(!margin.isEmpty() && !isDuration(margin)){
				GUIHelper.showValidationErrorAndFocus(this, I18N.tf("validation.date.margin", margin), null, null, marginField);

				return false;
			}
		}

		return true;
	}

	/** @return	Whether the text is an ISO 8601 duration (P5Y, P6M, P1Y6M, P10D, PT12H...). */
	private static boolean isDuration(final String text){
		try{
			Period.parse(text);
			return true;
		}
		catch(final DateTimeParseException ignored){
			try{
				Duration.parse(text);
				return true;
			}
			catch(final DateTimeParseException ignoredToo){
				return false;
			}
		}
	}

}
