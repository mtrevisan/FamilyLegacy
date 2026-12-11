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
package io.github.mtrevisan.familylegacy.ui.bindings;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.ui.helpers.DualActionListEnhancer;
import io.github.mtrevisan.familylegacy.ui.helpers.DualActionTextFieldEnhancer;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.TextRendering;
import org.apache.commons.lang3.StringUtils;

import javax.swing.AbstractAction;
import javax.swing.ActionMap;
import javax.swing.DefaultListModel;
import javax.swing.Icon;
import javax.swing.InputMap;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListModel;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.text.JTextComponent;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;


public class BindingsHelper{

	private static final Color COLOR_BACKGROUND = UIManager.getColor("TextField.background");
	public static final Color COLOR_FOREGROUND_ENABLED = UIManager.getColor("TextField.foreground");
	public static final Color COLOR_FOREGROUND_DISABLED = UIManager.getColor("Label.disabledForeground");


	private BindingsHelper(){}


	/**
	 * Installs behavior with full control over the popup menu structure.
	 * <p>
	 * The menu is built using a {@link MenuBuilder} that lets you specify the exact
	 * sequence of items, separators, and their enabled state. The popup is re‑created
	 * each time it is shown, so enabled states are always current.
	 *
	 * @param component	The component to enhance.
	 * @param doubleClickAction	Action invoked on double‑click (it may be {@code null}).
	 * @param keyInsertAction	Action invoked by the INSERT key (it may be {@code null}).
	 * @param keyDeleteAction	Action invoked by the DELETE key (it may be {@code null}).
	 * @param menuBuilder	Consumer that defines the popup menu structure.
	 */
	public static void installBehavior(final JComponent component, final Runnable doubleClickAction,
			final Runnable shiftDoubleClickAction, final Runnable keyInsertAction, final Runnable keyDeleteAction,
			final Consumer<MenuBuilder> menuBuilder){
		final Supplier<Boolean> hasSelection = buildSelectionSupplier(component);
		installBehavior(component, hasSelection, doubleClickAction, shiftDoubleClickAction, keyInsertAction,
			keyDeleteAction, menuBuilder);
	}

	/**
	 * Installs behavior with full control over the popup menu structure and custom selection supplier.
	 */
	private static <T> void move(final JList<T> list, final boolean up){
		if(!(list.getModel() instanceof DefaultListModel<T> model))
			return;

		if(up)
			GUIHelper.moveSelectedItemUp(list, model);
		else
			GUIHelper.moveSelectedItemDown(list, model);
	}

	public static void installBehavior(final JComponent component, final Supplier<Boolean> hasSelection,
			final Runnable doubleClickAction, final Runnable shiftDoubleClickAction, final Runnable keyInsertAction,
			final Runnable keyDeleteAction, final Consumer<MenuBuilder> menuBuilder){
		component.setBackground(COLOR_BACKGROUND);
		component.setToolTipText(I18N.t(shiftDoubleClickAction == null? "tooltip.text": "tooltip.dual_action_text"));
		if(component instanceof JTextComponent field){
			field.setEditable(false);

			//a field that has not been loaded yet must already show the placeholder
			if(component instanceof BoundTextField btf && !btf.isReadOnly() && StringUtils.isEmpty(btf.getText()))
				btf.setText(null);
		}
		else if(component instanceof JList<?> list)
			list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

		// Collect the menu entries from the builder
		final MenuBuilder builder = new MenuBuilder(hasSelection);
		menuBuilder.accept(builder);
		//the items of a list that can be arranged can be moved from the menu too (and with Ctrl + Up and Ctrl + Down, or by dragging)
		if(component instanceof JList<?> movable && Boolean.TRUE.equals(movable.getClientProperty(GUIHelper.PROPERTY_REORDERABLE))){
			builder.separator();
			//moving makes sense only if there is somewhere to go: a single element, or the first/last one, cannot move that way
			builder.item(I18N.t("popupmenu.move_up"), () -> move(movable, true),
				() -> hasSelection.get() && movable.getSelectedIndex() > 0);
			builder.item(I18N.t("popupmenu.move_down"), () -> move(movable, false),
				() -> hasSelection.get() && movable.getSelectedIndex() < movable.getModel().getSize() - 1);
		}
		final List<MenuBuilder.MenuEntry> entries = builder.getEntries();

		// Mouse listener for popup trigger and double‑click
		component.addMouseListener(new MouseAdapter(){
			// Action selected by the second press of a double-click; it is run on release, when the mouse gesture is complete
			private Runnable pendingAction;

			@Override
			public void mousePressed(final MouseEvent e){
				pendingAction = null;

				if(SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 2 && hasSelection.get()){
					pendingAction = (shiftDoubleClickAction != null && e.isShiftDown()
						? shiftDoubleClickAction
						: doubleClickAction);
					e.consume();
				}
				else if(e.isPopupTrigger())
					showPopup(e);
			}

			@Override
			public void mouseReleased(final MouseEvent me){
				if(pendingAction != null){
					final Runnable action = pendingAction;
					pendingAction = null;
					me.consume();

					// Run after the release has been fully dispatched, so that a modal dialog opened by the action does not
					// leave the double-click gesture half-processed
					SwingUtilities.invokeLater(action);
				}
				else if(me.isPopupTrigger())
					showPopup(me);
			}

			private void showPopup(final MouseEvent me){
				// Ensure the clicked item gets selected
				if(component instanceof JList<?> list){
					final int index = list.locationToIndex(me.getPoint());
					if(index >= 0 && !list.isSelectedIndex(index))
						list.setSelectedIndex(index);
				}

				// Build the popup from scratch (enabled states are evaluated now)
				final JPopupMenu popup = buildPopup(entries);
				popup.show(component, me.getX(), me.getY());
			}
		});

		if(shiftDoubleClickAction != null){
			if(component instanceof JList<?> list)
				// Global Shift listener to change cursor even without focus
				DualActionListEnhancer.install(list);
			else if(component instanceof JTextField field)
				// Global Shift listener to change cursor even without focus
				DualActionTextFieldEnhancer.install(field);
		}

		// Keyboard shortcuts
		if(keyInsertAction != null)
			addKeyboardShortcut(component, KeyEvent.VK_INSERT, "insert-action", keyInsertAction);
		if(keyDeleteAction != null){
			addKeyboardShortcut(component, KeyEvent.VK_DELETE, "delete-action", () -> {
				if(hasSelection.get())
					keyDeleteAction.run();
			});
		}
	}

	private static void addKeyboardShortcut(final JComponent component, final int virtualKey, final String actionMapKey,
		final Runnable action){
		final InputMap inputMap = component.getInputMap();
		inputMap.put(KeyStroke.getKeyStroke(virtualKey, 0), actionMapKey);
		final ActionMap actionMap = component.getActionMap();
		actionMap.put(actionMapKey, new AbstractAction(){
				@Override
				public void actionPerformed(final ActionEvent ae){
					action.run();
				}
			});
	}

	private static JPopupMenu buildPopup(final List<MenuBuilder.MenuEntry> entries){
		final JPopupMenu popup = new JPopupMenu();
		for(final MenuBuilder.MenuEntry entry : entries){
			if(entry.isSeparator())
				popup.addSeparator();
			else{
				final JMenuItem item = new JMenuItem(entry.label());
				item.addActionListener(ev -> entry.action().run());
				item.setEnabled(entry.enabledCondition().get());
				popup.add(item);
			}
		}
		return popup;
	}

	private static Supplier<Boolean> buildSelectionSupplier(final JComponent component){
		if(component instanceof JList<?> list)
			return () -> (list.getSelectedIndex() != -1);

		if(component instanceof JTextComponent)
			return () -> true;

		if(component instanceof JButton button)
			return () -> {
				final Icon icon = button.getIcon();
				return (icon != null);
			};

		// For other components, no meaningful selection; default to false
		return () -> false;
	}

	private static boolean isPlaceholder(final String text){
		return I18N.t("placeholder.text").equals(text);
	}

	public static void updateDisplay(final JTextComponent component, final Supplier<Boolean> hasData,
		final Supplier<String> getText){
		SwingUtilities.invokeLater(() -> {
			//one timer for each component, restarted with the latest request: a request is not worth a timer of its own
			DisplayUpdate update = (DisplayUpdate)component.getClientProperty(DISPLAY_UPDATE_KEY);
			if(update == null){
				update = new DisplayUpdate(component);
				component.putClientProperty(DISPLAY_UPDATE_KEY, update);
			}
			update.hasData = hasData;
			update.getText = getText;
			update.timer.restart();
		});
	}

	private static final String DISPLAY_UPDATE_KEY = "bindings.displayUpdate";

	/** The pending display of a text component: what to show once the timer fires. */
	private static final class DisplayUpdate{

		private final Timer timer;
		private Supplier<Boolean> hasData;
		private Supplier<String> getText;


		private DisplayUpdate(final JTextComponent component){
			timer = new Timer(100, e -> {
				if(hasData.get()){
					component.setText(getText.get());
					component.setForeground(COLOR_FOREGROUND_ENABLED);
				}
				else{
					if(component instanceof BoundTextField btf)
						btf.forceSetText(I18N.t("placeholder.text"));
					else
						component.setText(I18N.t("placeholder.text"));
					component.setForeground(COLOR_FOREGROUND_DISABLED);
				}
			});
			timer.setRepeats(false);
		}

	}

	public static void updateDisplay(final JTextComponent component, final Supplier<Boolean> hasData,
		final Supplier<String> getText, final Consumer<String> setText){
		if(!component.isShowing())
			return;

		if(hasData.get()){
			setText.accept(getText.get());
			component.setForeground(COLOR_FOREGROUND_ENABLED);
		}
		else{
			setText.accept(I18N.t("placeholder.text"));
			component.setForeground(COLOR_FOREGROUND_DISABLED);
		}

		component.revalidate();
		component.repaint();
	}


	public static String getText(final String value){
		if(isPlaceholder(value))
			return null;

		return (value != null? value.trim(): null);
	}

	public static void setText(final String value, final JTextComponent component, final Consumer<String> setText){
		if(StringUtils.isNotEmpty(value)){
			setText.accept(value);
			component.setForeground(COLOR_FOREGROUND_ENABLED);
		}
		else{
			setText.accept(I18N.t("placeholder.text"));
			component.setForeground(COLOR_FOREGROUND_DISABLED);
		}

		if(component.isShowing()){
			component.revalidate();
			component.repaint();
		}
	}


	/**
	 * Decorates or creates a JList that paints a placeholder when empty.
	 */
	public static <E> JList<E> createList(final ListModel<E> model){
		return new JList<>(model){
			@Override
			protected void paintComponent(final Graphics g){
				super.paintComponent(g);

				// If the list is empty, draw the placeholder text directly on the JList graph.
				if(getModel().getSize() == 0){
					final Graphics2D g2 = (Graphics2D)g.create();
					try{
						TextRendering.apply(g2);
						g2.setColor(COLOR_FOREGROUND_DISABLED);
						g2.setFont(getFont());

						final FontMetrics fm = g2.getFontMetrics();
						g2.drawString(I18N.t("placeholder.list.no_items"), 2, fm.getAscent() + 3);
					}
					finally{
						g2.dispose();
					}
				}
			}
		};
	}

}