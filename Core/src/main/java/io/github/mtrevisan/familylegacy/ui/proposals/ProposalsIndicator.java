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
package io.github.mtrevisan.familylegacy.ui.proposals;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import java.awt.Cursor;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Supplier;


/** "N proposals to review" at the end of the toolbar: it shows only while the inbox is not empty; a click opens the list. */
public final class ProposalsIndicator extends JLabel{

	private static final long serialVersionUID = 1L;


	private final transient ProposalsController controller;
	private final transient Runnable refresh = () -> SwingUtilities.invokeLater(this::refresh);


	/**
	 * @param window	The window the list opens over.
	 * @param controller	The inbox.
	 * @param liveModel	Gives the file being edited.
	 */
	public ProposalsIndicator(final Window window, final ProposalsController controller, final Supplier<FLEFModel> liveModel){
		this.controller = controller;

		setBorder(new EmptyBorder(0, 10, 0, 10));
		setForeground(UIManager.getColor("Label.foreground"));
		setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		setToolTipText(I18N.t("proposals.indicator.tooltip"));
		addMouseListener(new MouseAdapter(){
			@Override
			public void mouseClicked(final MouseEvent e){
				ProposalsDialog.show(window, liveModel);
			}
		});
		controller.inbox().addListener(refresh);
		refresh();
	}


	/** Stops following the inbox (the window is closed). */
	public void release(){
		controller.inbox().removeListener(refresh);
	}

	private void refresh(){
		final int pending = controller.pendingCount();
		setVisible(pending > 0);
		setText(pending > 0? I18N.tf("proposals.indicator", pending): "");
		revalidate();
	}

}
