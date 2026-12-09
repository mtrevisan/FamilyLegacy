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
import org.junit.jupiter.api.Test;

import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;


/** A text longer than its field shows its start, not its end, unless the user is writing in it. */
class TextFieldStartTest{

	private static void flush() throws Exception{
		SwingUtilities.invokeAndWait(() -> {});
	}


	@Test
	void aTextSetByTheProgramShowsItsStart() throws Exception{
		final JTextField field = new JTextField(10);
		TextFieldStart.attach(field);

		SwingUtilities.invokeAndWait(() -> field.setText("a text that is far longer than the field that shows it"));
		flush();

		Assertions.assertEquals(0, field.getCaretPosition());
	}

	@Test
	void aTextSetBeforeTheFieldIsAttachedShowsItsStart() throws Exception{
		final JTextField field = new JTextField(10);
		//(on the event dispatch thread the caret goes to the end of the text, as in the application)
		SwingUtilities.invokeAndWait(() -> field.setText("a text that is far longer than the field that shows it"));
		Assertions.assertEquals(field.getText().length(), field.getCaretPosition());

		SwingUtilities.invokeAndWait(() -> TextFieldStart.attach(field));

		Assertions.assertEquals(0, field.getCaretPosition());
	}

	@Test
	void aTextAreaShowsItsStartToo() throws Exception{
		final JTextArea area = new JTextArea(3, 10);
		TextFieldStart.attach(area);

		SwingUtilities.invokeAndWait(() -> area.setText("a text that is far longer than the area that shows it\nsecond\nthird\nfourth\nfifth"));
		flush();

		Assertions.assertEquals(0, area.getCaretPosition());
	}

	@Test
	void aFieldIsAttachedOnce() throws Exception{
		final JTextField field = new JTextField(10);
		TextFieldStart.attach(field);
		final int listeners = field.getFocusListeners().length;
		TextFieldStart.attach(field);

		field.setText("abcdefghijklmnopqrstuvwxyz");
		flush();

		Assertions.assertEquals(0, field.getCaretPosition());
		Assertions.assertEquals(listeners, field.getFocusListeners().length);
	}

}
