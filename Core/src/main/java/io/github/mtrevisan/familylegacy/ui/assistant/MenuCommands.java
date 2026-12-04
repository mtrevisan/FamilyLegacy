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
package io.github.mtrevisan.familylegacy.ui.assistant;

import io.github.mtrevisan.familylegacy.assistant.AssistantContext;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JRootPane;
import javax.swing.KeyStroke;
import javax.swing.MenuElement;
import javax.swing.RootPaneContainer;
import java.awt.Component;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;


/**
 * The commands of the menu bar of a window, to find them in the palette of the Research Assistant: the items that can be chosen now, each
 * with the path of the menus it is in. The menu bar is read as it is (nothing here knows what the menus hold), so a new menu item is
 * found without anything being registered.
 */
final class MenuCommands{

	/** The separator of the names of the menus in the path of a command. */
	static final String PATH_SEPARATOR = " > ";


	/**
	 * A command of the menu bar.
	 *
	 * @param path        the menus the command is in, from the first one (without the command itself)
	 * @param title       the text of the command, without the dots that say it opens a dialog
	 * @param shortcut    the key of the command (e.g. {@code Ctrl+O}), or an empty text
	 * @param item        the menu item
	 */
	record Entry(String path, String title, String shortcut, JMenuItem item){

		/** @return the command with its menus, as in the menu bar (e.g. {@code File > Open}) */
		String fullPath(){
			return (path.isEmpty()? title: path + PATH_SEPARATOR + title);
		}

		/** Chooses the command, as if the user did it in the menu. */
		void run(){
			item.doClick(0);
		}

	}


	private MenuCommands(){}


	/**
	 * @param context the context of the palette
	 * @return the commands of the menu bar of the window of the context (none if the window has no menu bar: an editor has none, and what
	 * the menu bar of the main window holds is not meant for a window that is over it)
	 */
	static List<Entry> of(final AssistantContext context){
		return (context instanceof SwingAssistantContext swing? of(swing.owner()): List.of());
	}

	/** @return the commands of the menu bar of a window (none if it has no menu bar) */
	static List<Entry> of(final Window window){
		final JRootPane rootPane = (window instanceof RootPaneContainer container? container.getRootPane(): null);
		final JMenuBar bar = (rootPane != null? rootPane.getJMenuBar(): null);
		if(bar == null)
			return List.of();

		final List<Entry> entries = new ArrayList<>();
		for(final MenuElement element : bar.getSubElements())
			if(element instanceof JMenuItem root)
				collect(root, StringUtils.EMPTY, entries);
		return entries;
	}

	private static void collect(final JMenuItem item, final String parentPath, final List<Entry> entries){
		if(!item.isVisible() || !item.isEnabled())
			return;

		final String title = clean(item.getText());
		if(item instanceof JMenu menu){
			final String path = (parentPath.isEmpty()? title: parentPath + PATH_SEPARATOR + title);
			for(final Component child : menu.getMenuComponents())
				if(child instanceof JMenuItem childItem)
					collect(childItem, path, entries);
		}
		else if(!title.isEmpty())
			entries.add(new Entry(parentPath, title, shortcutOf(item), item));
	}

	/** @return the text of an item without the dots that say it opens a dialog, and without the surrounding spaces */
	private static String clean(final String text){
		return StringUtils.strip(Strings.CS.removeEnd(StringUtils.strip(text), "..."));
	}

	private static String shortcutOf(final JMenuItem item){
		final KeyStroke accelerator = item.getAccelerator();
		if(accelerator == null)
			return StringUtils.EMPTY;

		final String modifiers = InputEvent.getModifiersExText(accelerator.getModifiers());
		final String key = KeyEvent.getKeyText(accelerator.getKeyCode());
		return (modifiers.isEmpty()? key: modifiers + "+" + key);
	}

}
