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

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JList;
import javax.swing.JPopupMenu;
import javax.swing.JScrollBar;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTree;
import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import java.awt.Component;


/**
 * Tells when the arrow keys (and Enter) belong to the component that has the focus, or to a menu that is open, and so a global key
 * handler (the timeline, the spatial navigation of the charts) must leave them alone.
 */
public final class ArrowKeyOwners{

	private ArrowKeyOwners(){}


	/**
	 * @param focusOwner	The component that has the focus (may be {@code null}).
	 * @return	Whether the arrows move something inside it: a table, a list, a tree, a text, a combo, a popup, an open menu...
	 */
	public static boolean usesArrows(final Component focusOwner){
		if(MenuSelectionManager.defaultManager().getSelectedPath().length > 0)
			return true;
		if(focusOwner == null)
			return false;

		return (focusOwner instanceof JTextComponent || focusOwner instanceof JTable || focusOwner instanceof JList<?>
			|| focusOwner instanceof JTree || focusOwner instanceof JComboBox<?> || focusOwner instanceof JSlider
			|| focusOwner instanceof JScrollBar || focusOwner instanceof JSplitPane
			|| focusOwner instanceof JSpinner || focusOwner instanceof JTabbedPane || focusOwner instanceof AbstractButton
			|| SwingUtilities.getAncestorOfClass(JPopupMenu.class, focusOwner) != null
			|| SwingUtilities.getAncestorOfClass(JSpinner.class, focusOwner) != null);
	}

}
