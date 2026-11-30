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
package io.github.mtrevisan.familylegacy.ui.aiaccess;

import io.github.mtrevisan.familylegacy.i18n.I18N;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import java.awt.Cursor;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;


/**
 * "AI access on, N calls" at the end of the toolbar: it shows only while the server runs, so that the user always sees that a program can
 * read the file; a click opens the access window.
 */
public final class AiAccessIndicator extends JLabel{

	private static final long serialVersionUID = 1L;


	private final transient AiAccessController controller;
	private final transient Runnable refresh = () -> SwingUtilities.invokeLater(this::refresh);


	/**
	 * @param window	The window the access window opens over.
	 * @param controller	The access it shows.
	 */
	public AiAccessIndicator(final Window window, final AiAccessController controller){
		this.controller = controller;

		setBorder(new EmptyBorder(0, 10, 0, 10));
		setForeground(UIManager.getColor("Component.warning.focusedBorderColor") != null
			? UIManager.getColor("Component.warning.focusedBorderColor")
			: UIManager.getColor("Label.foreground"));
		setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		setToolTipText(I18N.t("ai_access.indicator.tooltip"));
		addMouseListener(new MouseAdapter(){
			@Override
			public void mouseClicked(final MouseEvent e){
				AiAccessDialog.show(window);
			}
		});
		controller.addListener(refresh);
		refresh();
	}


	/** Stops following the controller (the window is closed). */
	public void release(){
		controller.removeListener(refresh);
	}

	private void refresh(){
		setVisible(controller.isRunning());
		setText(controller.isRunning()? I18N.tf("ai_access.indicator", controller.calls()): "");
		revalidate();
	}

}
