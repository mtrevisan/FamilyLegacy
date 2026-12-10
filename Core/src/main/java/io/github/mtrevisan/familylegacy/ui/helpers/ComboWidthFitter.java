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

import javax.swing.JComboBox;
import javax.swing.JList;
import javax.swing.ListCellRenderer;
import javax.swing.SwingUtilities;
import java.awt.AWTEvent;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.HierarchyEvent;


/**
 * Makes every combo box wide enough for its longest item.
 * <p>
 * The Swing look and feels measure a combo box when its first item is added and keep that measure, so a combo box that is filled one
 * item at a time is as wide as its first item ("Any") and the longer ones are cut ("To ..."). Here every combo box is measured again
 * when it is shown, with all its items; a combo box whose preferred size was set on purpose is left alone.
 */
public final class ComboWidthFitter{

	/** More items than this are not measured (the list is long, and a width taken from it would be unwanted). */
	private static final int MAX_ITEMS = 200;
	/** The widest a combo box can become because of its items. */
	private static final int MAX_WIDTH = 480;
	/** The room for the arrow button and the margins. */
	private static final int EXTRA_WIDTH = 8;

	private static boolean installed;


	private ComboWidthFitter(){}


	/** Starts watching the combo boxes that are shown (only once). */
	public static synchronized void install(){
		if(installed)
			return;

		installed = true;
		final AWTEventListener listener = event -> {
			if(event instanceof HierarchyEvent hierarchy
					&& (hierarchy.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0
					&& hierarchy.getComponent() instanceof JComboBox<?> combo
					&& combo.isShowing())
				fit(combo);
		};
		Toolkit.getDefaultToolkit().addAWTEventListener(listener, AWTEvent.HIERARCHY_EVENT_MASK);
	}

	/**
	 * Widens the combo box to the longest of its items.
	 *
	 * @param combo	The combo box.
	 */
	public static void fit(final JComboBox<?> combo){
		final int count = combo.getItemCount();
		if(count < 2 || count > MAX_ITEMS || combo.isPreferredSizeSet())
			return;

		final Dimension current = combo.getPreferredSize();
		final int widest = widestItem(combo, count) + EXTRA_WIDTH + combo.getHeight() / 2;
		final int width = Math.min(widest, MAX_WIDTH);
		if(width <= current.width)
			return;

		combo.setPreferredSize(new Dimension(width, current.height));
		final Component parent = combo.getParent();
		if(parent != null)
			SwingUtilities.invokeLater(() -> {
				parent.invalidate();
				final Component top = SwingUtilities.getRoot(parent);
				if(top != null)
					top.validate();
			});
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private static int widestItem(final JComboBox combo, final int count){
		final ListCellRenderer renderer = combo.getRenderer();
		final JList list = new JList();
		final Insets insets = combo.getInsets();
		int widest = 0;
		for(int i = 0; i < count; i ++){
			final Component c = renderer.getListCellRendererComponent(list, combo.getItemAt(i), i, false, false);
			widest = Math.max(widest, c.getPreferredSize().width);
		}
		return widest + insets.left + insets.right;
	}

}
