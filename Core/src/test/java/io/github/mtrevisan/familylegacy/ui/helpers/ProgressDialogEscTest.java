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

import io.github.mtrevisan.familylegacy.ui.helpers.ProgressDialog;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.awt.event.ActionEvent;
import java.util.concurrent.atomic.AtomicInteger;


/** ESC always gets out of a progress dialog: it tells the task if there is one to tell, and closes the dialog if the task cannot be told. */
class ProgressDialogEscTest{

	private static void pressEsc(final javax.swing.JRootPane rootPane){
		rootPane.getActionForKeyStroke(GUIHelper.ESCAPE_STROKE)
			.actionPerformed(new ActionEvent(rootPane, ActionEvent.ACTION_PERFORMED, "esc"));
	}

	@Test
	void escClosesTheDialogWhoseTaskCannotBeStopped() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless());

		SwingUtilities.invokeAndWait(() -> {
			final ProgressDialog dialog
				= new ProgressDialog(null, "Work", "Working");
			Assertions.assertTrue(dialog.isDisplayable());

			pressEsc(dialog.getRootPane());

			Assertions.assertFalse(dialog.isDisplayable());
		});
	}

	@Test
	void escTellsTheTaskOfTheDialogThatCanBeStopped() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless());

		SwingUtilities.invokeAndWait(() -> {
			final ProgressDialog dialog
				= new ProgressDialog(null, "Work", "Working");
			final AtomicInteger told = new AtomicInteger();
			dialog.onCancel(told::incrementAndGet);

			pressEsc(dialog.getRootPane());
			pressEsc(dialog.getRootPane());

			Assertions.assertEquals(1, told.get());
			Assertions.assertTrue(dialog.isCancelRequested());
			dialog.dispose();
		});
	}

	@Test
	void escClosesTheReportDialogWhoseTaskCannotBeStopped() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless());

		SwingUtilities.invokeAndWait(() -> {
			final ProgressDialog dialog = new ProgressDialog(null, "Report");

			pressEsc(dialog.getRootPane());

			Assertions.assertFalse(dialog.isDisplayable());
		});
	}

}
