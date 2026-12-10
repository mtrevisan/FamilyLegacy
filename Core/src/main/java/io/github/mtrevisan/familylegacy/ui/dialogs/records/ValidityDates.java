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
package io.github.mtrevisan.familylegacy.ui.dialogs.records;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.readers.date.ValidityOrder;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.ui.dialogs.structures.DateField;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;

import javax.swing.BorderFactory;
import javax.swing.JPanel;


/** The validity (from, to) of a record in its editor: the panel with the two dates, and the check that it does not end before it begins. */
final class ValidityDates{

	private ValidityDates(){}


	/** @return	The titled panel with the two dates of the validity range. */
	static JPanel panel(final DateField validFrom, final DateField validTo){
		final JPanel panel = GUIHelper.createLabelFieldPanel(5, "[]5[]");
		panel.setBorder(BorderFactory.createTitledBorder(I18N.t("dialog.validity.range")));
		GUIHelper.addLabeledComponent(panel, I18N.l("dialog.valid_from"), validFrom);
		GUIHelper.addLabeledComponent(panel, I18N.l("dialog.valid_to"), validTo);

		return panel;
	}


	/**
	 * @param validFrom	The start of the validity, may be {@code null}.
	 * @param validTo	The end of the validity, may be {@code null}.
	 * @return	The message to show if the end is before the start, {@code null} if the dates are in order (or cannot be compared).
	 */
	static String problem(final FLEFRecord validFrom, final FLEFRecord validTo){
		return (ValidityOrder.isReversed(validFrom, validTo)
			? I18N.tf("validation.date.order", I18N.t("dialog.valid_from"), I18N.t("dialog.valid_to"))
			: null);
	}

}
