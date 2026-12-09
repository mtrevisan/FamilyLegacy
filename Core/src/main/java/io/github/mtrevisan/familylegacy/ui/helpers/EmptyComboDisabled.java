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

import javax.swing.ComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.event.ListDataEvent;
import javax.swing.event.ListDataListener;
import java.awt.AWTEvent;
import java.awt.Toolkit;
import java.awt.event.HierarchyEvent;


/**
 * A read-only combo box with nothing to choose (no item, or only {@code null} items) is disabled, in every window of the application: its
 * popup would be an empty white rectangle. It is enabled again as soon as it has something to choose.
 * <p>
 * What the program wants is not lost: a combo box the program disabled stays disabled when it gets items, and one the program enabled is
 * disabled only while it is empty. An editable combo box is left as it is (the user can write in it).
 * </p>
 */
public final class EmptyComboDisabled{

	private static final String ATTACHED = "emptyComboDisabled.attached";

	private static boolean installed;


	private EmptyComboDisabled(){}


	/** Does it for every combo box of the application, when it is shown (once: calling it again does nothing). */
	public static synchronized void install(){
		if(installed)
			return;

		installed = true;
		Toolkit.getDefaultToolkit()
			.addAWTEventListener(EmptyComboDisabled::onEvent, AWTEvent.HIERARCHY_EVENT_MASK);
	}

	private static void onEvent(final AWTEvent event){
		if(event instanceof final HierarchyEvent hierarchy && (hierarchy.getChangeFlags() & HierarchyEvent.DISPLAYABILITY_CHANGED) != 0
				&& hierarchy.getComponent() instanceof final JComboBox<?> combo && combo.isDisplayable())
			attach(combo);
	}

	/**
	 * Keeps the combo box disabled while it has nothing to choose (once for each combo box).
	 *
	 * @param combo	The combo box.
	 */
	public static void attach(final JComboBox<?> combo){
		if(Boolean.TRUE.equals(combo.getClientProperty(ATTACHED)))
			return;

		combo.putClientProperty(ATTACHED, Boolean.TRUE);
		new Tracker(combo);
	}

	/** Whether there is nothing to choose: no item, or only {@code null} items. */
	public static boolean isEmpty(final JComboBox<?> combo){
		final ComboBoxModel<?> model = combo.getModel();
		for(int i = 0; i < model.getSize(); i ++)
			if(model.getElementAt(i) != null)
				return false;
		return true;
	}


	private static final class Tracker implements ListDataListener{

		private final JComboBox<?> combo;
		private ComboBoxModel<?> model;
		/** What the program wants (the last enabled state it set). */
		private boolean wanted;
		private boolean applying;
		/** Whether the combo box is disabled by us (it is empty) and not by the program. */
		private boolean autoDisabled;


		private Tracker(final JComboBox<?> combo){
			this.combo = combo;
			wanted = combo.isEnabled();

			combo.addPropertyChangeListener(event -> {
				switch(event.getPropertyName()){
					case "enabled" -> {
						//(JComboBox fires the event twice, the second time after our own change: a "disabled" while we disabled it is not the program)
						if(!applying && event.getNewValue() instanceof final Boolean value && (value || !autoDisabled)){
							wanted = value;
							update();
						}
					}
					case "model" -> {
						rebind();
						update();
					}
					case "editable" -> update();
					default -> {}
				}
			});
			rebind();
			update();
		}

		private void rebind(){
			if(model != null)
				model.removeListDataListener(this);
			model = combo.getModel();
			model.addListDataListener(this);
		}

		private void update(){
			final boolean enabled = wanted && (combo.isEditable() || !isEmpty(combo));
			autoDisabled = wanted && !enabled;
			if(combo.isEnabled() != enabled){
				applying = true;
				try{
					combo.setEnabled(enabled);
				}
				finally{
					applying = false;
				}
			}
		}

		@Override
		public void intervalAdded(final ListDataEvent e){
			update();
		}

		@Override
		public void intervalRemoved(final ListDataEvent e){
			update();
		}

		@Override
		public void contentsChanged(final ListDataEvent e){
			update();
		}

	}

}
