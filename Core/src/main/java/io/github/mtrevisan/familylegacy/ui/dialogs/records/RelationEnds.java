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
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.ui.bindings.BoundTextField;
import io.github.mtrevisan.familylegacy.ui.components.fields.EntityField;
import io.github.mtrevisan.familylegacy.ui.dialogs.structures.DateField;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;

import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import java.awt.Component;


/** What the editors of a relationship between two records (subject and target) have in common. */
final class RelationEnds{

	private RelationEnds(){}


	/**
	 * Fixes one end of the relationship to the record the editor was opened from: the field is filled and cannot be changed, the other
	 * one stays free.
	 *
	 * @param parentEntity	The record the editor was opened from (may be {@code null} or empty).
	 * @param pinned	The end to fix.
	 * @param other	The other end.
	 */
	static void pin(final BoundTextField parentEntity, final EntityField pinned, final EntityField other){
		if(parentEntity == null || parentEntity.isEmpty())
			return;

		pinned.setEntity(FLEFRecord.createMainRecord(parentEntity.getText(), parentEntity.getPath()));

		GUIHelper.setComponentEnabled(pinned, false);
		GUIHelper.setComponentEnabled(other, true);
	}

	/**
	 * Checks the validity dates, that both ends are given and that they are not the same record; the first problem is shown and its
	 * field focused.
	 *
	 * @param prefix	The prefix of the labels of the ends: {@code <prefix>.subject} and {@code <prefix>.target}.
	 * @return	Whether everything is in order.
	 */
	static boolean valid(final Component dialog, final JTabbedPane tabbedPane, final JPanel propertiesPanel, final String prefix,
			final EntityField subject, final EntityField target, final DateField validFrom, final DateField validTo){
		final String validityProblem = ValidityDates.problem(validFrom.getRecord(), validTo.getRecord());
		if(validityProblem != null){
			GUIHelper.showValidationErrorAndFocus(dialog, validityProblem, tabbedPane, propertiesPanel, validTo);

			return false;
		}

		final String subjectLabel = I18N.t(prefix + ".subject");
		final String targetLabel = I18N.t(prefix + ".target");
		if(!subject.hasData()){
			GUIHelper.showValidationErrorAndFocus(dialog, I18N.tf("validation.required", subjectLabel), tabbedPane, propertiesPanel,
				subject);

			return false;
		}

		if(!target.hasData()){
			GUIHelper.showValidationErrorAndFocus(dialog, I18N.tf("validation.required", targetLabel), tabbedPane, propertiesPanel,
				target);

			return false;
		}

		if(subject.equals(target)){
			GUIHelper.showValidationErrorAndFocus(dialog, I18N.tf("validation.required_not_same", subjectLabel, targetLabel),
				tabbedPane, propertiesPanel, subject);

			return false;
		}

		return true;
	}

}
