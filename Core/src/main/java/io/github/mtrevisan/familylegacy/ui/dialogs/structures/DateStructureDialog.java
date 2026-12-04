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
package io.github.mtrevisan.familylegacy.ui.dialogs.structures;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.ui.components.dates.DateStructurePanel;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;

import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.Window;
import java.util.Objects;
import java.util.function.Supplier;


/**
 * Dialog for editing a {@code DateStructure}. The value is mandatory (the selected tab refuses OK without it: a point needs its
 * date and calendar, a bounded or spanning date at least one bound, in order); the date itself is optional in the structures that hold
 * it: cancelling the dialog, or removing it from its field, leaves no {@code DATE} node.
 */
public class DateStructureDialog extends JDialog{

	private final DateStructurePanel datePanel;

	/** What the panel saves as it was when the dialog opened ({@code null} if it had no data): to know whether something was changed. */
	private final FLEFRecord initial;
	private FLEFRecord result;
	private boolean saved;


	/**
	 * Creates a new dialog to create a new record.
	 *
	 * @param parent	The parent window.
	 * @param model	The FLEF model.
	 * @return	A new dialog instance.
	 */
	public static DateStructureDialog createNew(final Window parent, final FLEFModel model, final String title){
		return createNew(parent, model, title, null);
	}

	/**
	 * @param placeSupplier	gives the id of the place of the event the date belongs to (can be {@code null})
	 * @see #createNew(Window, FLEFModel, String)
	 */
	public static DateStructureDialog createNew(final Window parent, final FLEFModel model, final String title,
			final Supplier<String> placeSupplier){
		return new DateStructureDialog(parent, model, title, null, placeSupplier);
	}

	/**
	 * Creates a new dialog to edit an existing record.
	 *
	 * @param parent	The parent window.
	 * @param model	The FLEF model.
	 * @param record	The record to edit (must not be {@code null}).
	 * @return	A new dialog instance.
	 */
	public static DateStructureDialog createEdit(final Window parent, final FLEFModel model, final String title,
			final FLEFRecord record){
		return createEdit(parent, model, title, record, null);
	}

	/**
	 * @param placeSupplier	gives the id of the place of the event the date belongs to (can be {@code null})
	 * @see #createEdit(Window, FLEFModel, String, FLEFRecord)
	 */
	public static DateStructureDialog createEdit(final Window parent, final FLEFModel model, final String title,
			final FLEFRecord record, final Supplier<String> placeSupplier){
		return new DateStructureDialog(parent, model, title, record, placeSupplier);
	}


	private DateStructureDialog(final Window parent, final FLEFModel model, final String title, final FLEFRecord record,
			final Supplier<String> placeSupplier){
		super(parent, title, ModalityType.APPLICATION_MODAL);

		datePanel = new DateStructurePanel(this, model);
		datePanel.setPlaceSupplier(placeSupplier);
		datePanel.load(record);
		initial = datePanel.save();


		initComponents();

		pack();

		setLocationRelativeTo(parent);
	}


	private void initComponents(){
		setLayout(GUIHelper.createLabelFieldLayout(10, "[grow][]"));

		// Date panel
		final JPanel dateWrapper = GUIHelper.createLabelFieldPanel(0, "[]");
		GUIHelper.addComponent(dateWrapper, datePanel);
		GUIHelper.addComponent(this, dateWrapper);

		final JPanel buttonPanel = GUIHelper.createButtonPanel(this,
			() -> {
				if(datePanel.validateData()){
					result = datePanel.save();
					saved = true;

					dispose();
				}
			},
			() -> {
				//ESC and the window X are the same as cancelling: what was changed is not thrown away without asking
				if(!Objects.equals(initial, datePanel.save()) && !MessageDialogs.confirmDiscard(this))
					return;

				saved = false;
				result = null;

				dispose();
			});
		add(buttonPanel, BorderLayout.SOUTH);
	}

	/**
	 * Returns the saved DATE_STRUCTURE record, or {@code null} if canceled or no data.
	 *
	 * @return the DATE_STRUCTURE record, or {@code null}
	 */
	public FLEFRecord getRecord(){
		return (saved? result: null);
	}

	/**
	 * Returns whether the dialog was saved (OK pressed).
	 *
	 * @return true if saved, false otherwise
	 */
	public boolean isSaved(){
		return saved;
	}


	static void main(final String[] args){
		try{
			UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
		}
		catch(final Exception ignored){}

		final FLEFModel model = new FLEFModel();

		SwingUtilities.invokeLater(() -> {
			final DateStructureDialog dialog = DateStructureDialog.createNew(null, model, "Date Test");
			dialog.setVisible(true);
		});
	}

}
