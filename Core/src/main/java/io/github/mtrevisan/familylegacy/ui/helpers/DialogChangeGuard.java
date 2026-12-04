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
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;


/**
 * Asks before throwing away what the user changed in an editor that is closed with ESC or the window X (the same as cancelling).
 * <p>
 * What the editor holds is read when it is shown (the texts, the toggles, the combos, the spinners, the sliders and the lists that are in
 * it), and read again when it is cancelled: if it is not the same, the user is asked. An editor with something that is not made of
 * those components (a crop, for example) gives it as an extra state.
 * </p>
 */
public final class DialogChangeGuard{

	private DialogChangeGuard(){}


	/**
	 * @param dialog	The editor.
	 * @param cancel	What cancelling does (it closes the editor).
	 * @return	The cancel action to give to the editor: it runs {@code cancel} unless something was changed and the user wants to keep
	 * 	editing.
	 */
	public static Runnable guard(final Window dialog, final Runnable cancel){
		return guard(dialog, () -> null, cancel);
	}

	/**
	 * @param dialog	The editor.
	 * @param extraState	Gives what the editor holds that is not in its components (compared with {@code equals}).
	 * @param cancel	What cancelling does (it closes the editor).
	 * @return	The cancel action to give to the editor: it runs {@code cancel} unless something was changed and the user wants to keep
	 * 	editing.
	 */
	public static Runnable guard(final Window dialog, final Supplier<Object> extraState, final Runnable cancel){
		final Object[] initial = {null};

		//every time the editor is shown (some are hidden and shown again, with other data), once it has been filled
		dialog.addComponentListener(new ComponentAdapter(){
			@Override
			public void componentShown(final ComponentEvent e){
				SwingUtilities.invokeLater(() -> initial[0] = stateOf(dialog, extraState));
			}
		});

		return () -> {
			if(initial[0] != null && !initial[0].equals(stateOf(dialog, extraState)) && !MessageDialogs.confirmDiscard(dialog))
				return;

			cancel.run();
		};
	}

	/** @return	What the components of the container hold. */
	static List<Object> stateOf(final Container container, final Supplier<Object> extraState){
		final List<Object> state = new ArrayList<>();
		collect(container, state);
		state.add(extraState.get());
		return state;
	}

	private static void collect(final Component component, final List<Object> state){
		if(component instanceof JTextComponent text)
			state.add(text.getText());
		else if(component instanceof JToggleButton toggle)
			state.add(toggle.isSelected());
		else if(component instanceof JComboBox<?> combo)
			state.add(combo.isEditable()? combo.getEditor().getItem(): combo.getSelectedItem());
		else if(component instanceof JSpinner spinner)
			state.add(spinner.getValue());
		else if(component instanceof JSlider slider)
			state.add(slider.getValue());
		else if(component instanceof JList<?> list){
			state.add(list.getModel().getSize());
			state.add(Arrays.toString(list.getSelectedIndices()));
		}

		//a button that is not a toggle holds nothing
		if(component instanceof Container container && !(component instanceof AbstractButton))
			for(final Component child : container.getComponents())
				collect(child, state);
	}

}
