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

import javax.swing.JPasswordField;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;
import java.awt.AWTEvent;
import java.awt.Toolkit;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.HierarchyEvent;


/**
 * A text that is longer than its field is shown from its start, cut at the end, never from its end: a text field that is not the one the
 * user is writing in (the text is set by the program, or the user left the field) shows the beginning of its text, in every window of
 * the application.
 * <p>
 * Swing moves the caret to the end of the text when the text is set, and the field scrolls to show the caret.
 * </p>
 */
public final class TextFieldStart{

	private static final String ATTACHED = "textFieldStart.attached";

	private static boolean installed;


	private TextFieldStart(){}


	/** Does it for every text field and text area (and derived) of the application, when it is shown (once: calling it again does nothing). */
	public static synchronized void install(){
		if(installed)
			return;

		installed = true;
		Toolkit.getDefaultToolkit()
			.addAWTEventListener(TextFieldStart::onEvent, AWTEvent.HIERARCHY_EVENT_MASK);
	}

	private static void onEvent(final AWTEvent event){
		if(event instanceof final HierarchyEvent hierarchy && (hierarchy.getChangeFlags() & HierarchyEvent.DISPLAYABILITY_CHANGED) != 0
				&& hierarchy.getComponent() instanceof final JTextComponent field
					&& (field instanceof JTextField || field instanceof JTextArea) && field.isDisplayable())
			attach(field);
	}

	/**
	 * Makes the field show the start of its text when it does not have the focus (once for each field).
	 *
	 * @param field	The text field or text area (a password field is left as it is).
	 */
	public static void attach(final JTextComponent field){
		if(field instanceof JPasswordField || Boolean.TRUE.equals(field.getClientProperty(ATTACHED)))
			return;

		field.putClientProperty(ATTACHED, Boolean.TRUE);
		showStart(field);
		field.getDocument()
			.addDocumentListener(new DocumentListener(){
				@Override
				public void insertUpdate(final DocumentEvent e){
					showStartLater(field);
				}

				@Override
				public void removeUpdate(final DocumentEvent e){
					showStartLater(field);
				}

				@Override
				public void changedUpdate(final DocumentEvent e){
					//(an attribute changed: the text is the same)
				}
			});
		field.addFocusListener(new FocusAdapter(){
			@Override
			public void focusLost(final FocusEvent e){
				showStart(field);
			}
		});
	}

	/** (the caret moves after the change: it is put back at the start after it) */
	private static void showStartLater(final JTextComponent field){
		if(!field.hasFocus())
			SwingUtilities.invokeLater(() -> showStart(field));
	}

	private static void showStart(final JTextComponent field){
		if(!field.hasFocus() && field.getCaretPosition() != 0 && field.getSelectionStart() == field.getSelectionEnd())
			field.setCaretPosition(0);
	}

}
