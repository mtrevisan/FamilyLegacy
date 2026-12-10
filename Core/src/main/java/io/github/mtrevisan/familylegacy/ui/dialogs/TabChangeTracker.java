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
package io.github.mtrevisan.familylegacy.ui.dialogs;

import io.github.mtrevisan.familylegacy.ui.components.ImageCarouselPanel;
import io.github.mtrevisan.familylegacy.ui.undo.ChangeStateHolder;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JList;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.text.JTextComponent;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;


/**
 * Tells which tabs of an editor hold something different from when the editor was shown: it compares what the components of each tab
 * hold (texts, toggles, combos, spinners, sliders, the items of the lists, the components that tell their own state) with what they
 * held at the beginning. A tab where the user changed something and then changed it back is not changed.
 */
final class TabChangeTracker{

	private final JTabbedPane tabs;
	private final Map<Component, List<Object>> initial = new IdentityHashMap<>();


	TabChangeTracker(final JTabbedPane tabs){
		this.tabs = tabs;
	}


	/** Takes what the tabs hold now as the unchanged state. */
	void capture(){
		initial.clear();
		for(int i = 0, count = tabs.getTabCount(); i < count; i ++){
			final Component tab = tabs.getComponentAt(i);
			initial.put(tab, stateOf(tab));
		}
	}

	/** @return	The tabs (their contents) that hold something different from the captured state. */
	Set<Component> changedTabs(){
		final Set<Component> changed = new LinkedHashSet<>();
		for(int i = 0, count = tabs.getTabCount(); i < count; i ++){
			final Component tab = tabs.getComponentAt(i);
			final List<Object> captured = initial.get(tab);
			if(captured != null && !captured.equals(stateOf(tab)))
				changed.add(tab);
		}
		return changed;
	}

	/**
	 * @param component	The content of a tab.
	 * @return	Whether the tab holds data the user (or the file) put there: a text that is not blank, an item in a list, a tag, a structure, a
	 * 	preferred image. A choice counts when one is made (a combo with a value, a check box ticked); a spinner does not: it always has a value, and a tab
	 * 	that is always marked tells nothing.
	 */
	static boolean hasContent(final Component component){
		if(component instanceof ImageCarouselPanel)
			return false;

		if(component instanceof ChangeStateHolder holder)
			return !isBlank(holder.changeState());
		if(component instanceof JTextComponent text){
			final String value = text.getText();
			return (value != null && !value.isBlank());
		}
		if(component instanceof JList<?> list)
			return (list.getModel().getSize() > 0);
		if(component instanceof JTable table)
			return (table.getRowCount() > 0);
		//(a combo and a spinner hold a text field, that is their value and not a text)
		if(component instanceof JComboBox<?> combo)
			return !isBlank(combo.isEditable()? combo.getEditor().getItem(): combo.getSelectedItem());
		if(component instanceof JSpinner)
			return false;
		if(component instanceof JToggleButton toggle)
			return toggle.isSelected();
		if(component instanceof Container container && !(component instanceof AbstractButton))
			for(final Component child : container.getComponents())
				if(hasContent(child))
					return true;
		return false;
	}

	/** @return	Whether what a component holds is nothing: no value, a blank text, a collection of nothing. */
	private static boolean isBlank(final Object state){
		switch(state){
			case null -> {
				return true;
			}
			case CharSequence text -> {
				return text.toString().isBlank();
			}
			case Collection<?> items -> {
				for(final Object item : items)
					if(!isBlank(item))
						return false;
				return true;
			}
			default -> {}
		}
		return false;
	}

	static List<Object> stateOf(final Component component){
		final List<Object> state = new ArrayList<>();
		collect(component, state);
		return state;
	}

	private static void collect(final Component component, final List<Object> state){
		//(the images are what the selected citation shows, loaded little by little: they are not something the user changed)
		if(component instanceof ImageCarouselPanel)
			return;

		if(component instanceof ChangeStateHolder holder)
			state.add(holder.changeState());
		else if(component instanceof JTextField || component instanceof JTextArea)
			state.add(((JTextComponent)component).getText());
		else if(component instanceof JToggleButton toggle)
			state.add(toggle.isSelected());
		else if(component instanceof JComboBox<?> combo)
			state.add(combo.isEditable()? combo.getEditor().getItem(): combo.getSelectedItem());
		else if(component instanceof JSpinner spinner)
			state.add(spinner.getValue());
		else if(component instanceof JSlider slider)
			state.add(slider.getValue());
		else if(component instanceof JList<?> list){
			final List<Object> items = new ArrayList<>();
			for(int i = 0, size = list.getModel().getSize(); i < size; i ++)
				items.add(list.getModel().getElementAt(i));
			state.add(items);
		}
		else if(component instanceof Container container && !(component instanceof AbstractButton))
			for(final Component child : container.getComponents())
				collect(child, state);
	}

}
