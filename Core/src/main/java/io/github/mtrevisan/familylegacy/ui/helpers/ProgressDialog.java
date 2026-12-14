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

import io.github.mtrevisan.familylegacy.i18n.I18N;
import org.apache.commons.lang3.StringUtils;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.concurrent.CancellationException;


/**
 * Modal progress dialog. Every mutator is safe to call from any
 * thread: it marshals to the EDT internally.
 * <p>
 * If the operation can be abandoned (it only reads, or computes, and its result is thrown away), it tells so with
 * {@link #onCancel(Runnable)}: ESC and the window X are then the same as cancelling. ESC always gets out of the dialog: an operation
 * that cannot be stopped (it gives no action) goes on without it, and whoever shows the dialog must be ready for that.
 * </p>
 */
public final class ProgressDialog extends JDialog{

	private final JProgressBar bar = new JProgressBar(0, 100);
	//the message does not dictate the width of the dialog: a text too long is cut by the label itself, with an ellipsis ("..."), and the
	//whole text is in the tooltip
	private final JLabel message = new JLabel(StringUtils.SPACE){
		@Override
		public Dimension getPreferredSize(){
			return new Dimension(0, super.getPreferredSize().height);
		}

		@Override
		public Dimension getMinimumSize(){
			return new Dimension(0, super.getMinimumSize().height);
		}

		@Override
		public void setText(final String text){
			super.setText(text);
			setToolTipText(text);
		}
	};
	private volatile Runnable cancelAction;
	private volatile boolean cancelRequested;


	/** A dialog that tells nothing but the percentage, until the first message comes. */
	public ProgressDialog(final Window owner, final String title){
		this(owner, title, StringUtils.SPACE);
	}

	public ProgressDialog(final Window owner, final String title, final String initialMessage){
		super(owner, title, ModalityType.APPLICATION_MODAL);

		setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);

		message.setText(initialMessage);

		final JPanel content = new JPanel(new BorderLayout(0, 10));
		content.setBorder(BorderFactory.createEmptyBorder(15, 20, 15, 20));
		content.add(message, BorderLayout.CENTER);
		content.add(bar, BorderLayout.SOUTH);

		bar.setIndeterminate(true);
		bar.setStringPainted(true);

		setContentPane(content);

		//ESC and the window X are the same as cancelling, if the operation can be cancelled
		getRootPane().registerKeyboardAction(e -> requestCancel(), GUIHelper.ESCAPE_STROKE, JComponent.WHEN_IN_FOCUSED_WINDOW);
		addWindowListener(new WindowAdapter(){
			@Override
			public void windowClosing(final WindowEvent e){
				requestCancel();
			}
		});

		//only the width is chosen: the height is the one the content needs
		setMinimumSize(new Dimension(360, 0));
		pack();
		setLocationRelativeTo(owner);
	}

	/**
	 * Tells that the operation can be abandoned: ESC and the window X then run the action (once), that must stop the operation and
	 * make it close the dialog.
	 *
	 * @param action	What to do when the user asks to cancel. It is called on the event dispatch thread.
	 */
	public void onCancel(final Runnable action){
		cancelAction = action;
	}

	/** @return	Whether the user asked to cancel the operation (ESC or the X of the window). */
	public boolean isCancelRequested(){
		return cancelRequested;
	}

	/**
	 * To be called by the operation, from its own thread, at the points where it can stop without leaving anything behind.
	 *
	 * @throws CancellationException	If the user asked to cancel: the operation must unwind, removing what it wrote.
	 */
	public void checkCancelled(){
		if(cancelRequested)
			throw new CancellationException();
	}

	/**
	 * The user asks to cancel: if the operation can be, it is told once. A dialog whose operation cannot be stopped is closed all the same
	 * (ESC always gets out of a dialog): the operation goes on without it, and whoever shows the dialog must be ready for that.
	 */
	private void requestCancel(){
		final Runnable action = cancelAction;
		if(action == null){
			close();
			return;
		}
		if(cancelRequested)
			return;

		cancelRequested = true;
		bar.setIndeterminate(true);
		bar.setString(null);
		message.setText(I18N.t("text.cancelling"));
		action.run();
	}

	/**
	 * @param percent 0-100 for a determinate step, or a negative value
	 *                to switch back to an indeterminate animation
	 * @param text    short description of the current step
	 */
	public void update(final int percent, final String text){
		SwingUtilities.invokeLater(() -> {
			//the operation is being abandoned: the dialog keeps saying so
			if(cancelRequested)
				return;

			if(percent < 0){
				bar.setIndeterminate(true);
				bar.setString(null);
			}
			else{
				bar.setIndeterminate(false);
				bar.setValue(percent);
				bar.setString(percent + "%");
			}
			message.setText(text);
		});
	}

	/**
	 * Closes the dialog. On the event dispatch thread it is closed at once: whoever closes it is about to show another modal window (the
	 * result of what it waited for), and a progress dialog that is still there, queued to be closed, would be under it, or over it.
	 */
	public void close(){
		if(SwingUtilities.isEventDispatchThread())
			dispose();
		else
			SwingUtilities.invokeLater(this::dispose);
	}

}
