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
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JTextField;
import javax.swing.JToolTip;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;
import java.awt.Component;
import java.awt.Container;
import java.awt.EventQueue;
import java.awt.FlowLayout;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;


/** A tooltip that is shown does not take the ESC that closes the dialog: one press is enough. */
class EscWithToolTipTest{

	private static boolean toolTipShown(final Container container){
		for(final Component component : container.getComponents()){
			if(component instanceof JToolTip && component.isShowing())
				return true;
			if(component instanceof Container child && toolTipShown(child))
				return true;
		}
		return false;
	}

	private static boolean toolTipShown(){
		for(final Window window : Window.getWindows())
			if(window.isShowing() && toolTipShown(window))
				return true;
		return false;
	}


	@Test
	void oneEscClosesTheDialogEvenIfATooltipIsShown() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		DialogEscapeSupport.install();
		final ToolTipManager manager = ToolTipManager.sharedInstance();
		final int initialDelay = manager.getInitialDelay();
		manager.setInitialDelay(0);
		try{
			int closedAtOnce = 0;
			final int trials = 12;
			for(int i = 0; i < trials; i ++){
				final JDialog[] dialog = new JDialog[1];
				final JButton[] button = new JButton[1];
				final JTextField[] field = new JTextField[1];
				SwingUtilities.invokeAndWait(() -> {
					dialog[0] = new JDialog();
					dialog[0].setLayout(new FlowLayout());
					field[0] = new JTextField(10);
					button[0] = new JButton("hover");
					//(the tooltip is the one of the component that has the focus: it is the one that gets the key first)
					field[0].setToolTipText("a tooltip");
					button[0].setFocusable(false);
					dialog[0].add(field[0]);
					dialog[0].add(button[0]);
					GUIHelper.installEscapeToClose(dialog[0]);
					dialog[0].pack();
					dialog[0].setVisible(true);
				});
				final long deadline = System.currentTimeMillis() + 3_000L;
				while(KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() != field[0] && System.currentTimeMillis() < deadline){
					SwingUtilities.invokeAndWait(() -> {
						dialog[0].toFront();
						field[0].requestFocusInWindow();
					});
					Thread.sleep(50L);
				}
				Assumptions.assumeTrue(KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() == field[0], "no focus");

				//the mouse rests over the field that has the focus: its tooltip is shown
				SwingUtilities.invokeAndWait(() -> {
					final long now = System.currentTimeMillis();
					field[0].dispatchEvent(new MouseEvent(field[0], MouseEvent.MOUSE_ENTERED, now, 0, 5, 5, 0, false));
					field[0].dispatchEvent(new MouseEvent(field[0], MouseEvent.MOUSE_MOVED, now, 0, 6, 6, 0, false));
				});
				final long tipDeadline = System.currentTimeMillis() + 2_000L;
				while(!toolTipShown() && System.currentTimeMillis() < tipDeadline)
					Thread.sleep(25L);
				Assumptions.assumeTrue(toolTipShown(), "the tooltip was not shown");

				//(the key goes through the focus manager and its dispatchers, as the key of the user does)
				final long now = System.currentTimeMillis();
				final Toolkit toolkit = Toolkit.getDefaultToolkit();
				final EventQueue queue = toolkit.getSystemEventQueue();
				queue.postEvent(new KeyEvent(field[0], KeyEvent.KEY_PRESSED, now, 0, KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED));
				queue.postEvent(new KeyEvent(field[0], KeyEvent.KEY_RELEASED, now + 10, 0, KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED));
				final long wait = System.currentTimeMillis() + 1_500L;
				while(dialog[0].isDisplayable() && System.currentTimeMillis() < wait)
					Thread.sleep(25L);

				if(!dialog[0].isDisplayable())
					closedAtOnce ++;
				SwingUtilities.invokeAndWait(() -> dialog[0].dispose());
				//(a new press after a release: the key is not held)
				Thread.sleep(50L);
			}
			Assertions.assertEquals(trials, closedAtOnce, "the dialog stayed open with the tooltip shown");
		}
		finally{
			manager.setInitialDelay(initialDelay);
		}
	}

}
