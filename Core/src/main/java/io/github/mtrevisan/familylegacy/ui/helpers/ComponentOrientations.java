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

import io.github.mtrevisan.reports.ReportDocument;

import javax.swing.JComponent;
import javax.swing.JPopupMenu;
import javax.swing.border.AbstractBorder;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import java.awt.AWTEvent;
import java.awt.Color;
import java.awt.Component;
import java.awt.ComponentOrientation;
import java.awt.Container;
import java.awt.Graphics;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.HierarchyEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowEvent;
import java.util.Locale;


/**
 * The direction of the user interface: for a language written from right to left (Arabic, Hebrew, Persian, Urdu...) every window, menu
 * and popup is mirrored (menu bar, toolbars, buttons, labels, tables, trees, tabs, split panes), as the {@link ComponentOrientation}
 * standard requires; for any other language nothing is done, so that nothing changes for it.
 * <p>
 * The layouts that must follow the direction are written with the logical constants ({@code LINE_START}, {@code LEADING}...), never
 * with the physical ones ({@code WEST}, {@code LEFT}...), which do not mirror.
 * <p>
 * What has a physical direction of its own (maps, the globe, the time axis, the image being edited) is marked with
 * {@link #keepLeftToRight(JComponent)}, and is left as it is together with what it contains.
 */
public final class ComponentOrientations{

	private static final String KEEP_LEFT_TO_RIGHT = "flef.keepLeftToRight";
	private static final char FIRST_STRONG_ISOLATE = '\u2068';
	private static final char POP_DIRECTIONAL_ISOLATE = '\u2069';

	private static boolean installed;
	private static ComponentOrientation orientation = ComponentOrientation.LEFT_TO_RIGHT;


	private ComponentOrientations(){}


	/**
	 * Sets the direction of the interface for the language, for every window opened from now on (call it before the first window is
	 * created, and once: the language is changed by restarting the application).
	 *
	 * @param locale	The language of the interface.
	 */
	public static void install(final Locale locale){
		orientation = orientationOf(locale);
		JComponent.setDefaultLocale(locale);
		if(installed || orientation.isLeftToRight())
			return;

		installed = true;
		Toolkit.getDefaultToolkit()
			.addAWTEventListener(event -> {
				if(event.getID() == WindowEvent.WINDOW_OPENED && event.getSource() instanceof Window window){
					apply(window, orientation);
					//the window is already laid out: it is laid out again, mirrored
					window.validate();
					window.repaint();
				}
				else if(event instanceof HierarchyEvent hierarchyEvent)
					onHierarchyChanged(hierarchyEvent);
			}, AWTEvent.WINDOW_EVENT_MASK | AWTEvent.HIERARCHY_EVENT_MASK);
	}

	/** @return	The direction of the text of a language (the standard one of Java knows only a few of them, so the one of the reports is used). */
	public static ComponentOrientation orientationOf(final Locale locale){
		return (ReportDocument.isRightToLeft(locale)? ComponentOrientation.RIGHT_TO_LEFT: ComponentOrientation.LEFT_TO_RIGHT);
	}

	/**
	 * @param text	A text that is not part of the sentence it is put into (an identifier, a code).
	 * @return	The text between a first-strong isolate and its end, so that its direction does not reorder the characters around it
	 * 	(a {@code [id]} inside a right-to-left sentence would have its brackets turned).
	 */
	public static String isolated(final String text){
		return FIRST_STRONG_ISOLATE + text + POP_DIRECTIONAL_ISOLATE;
	}

	/** @return	Whether the interface is written from right to left. */
	public static boolean isRightToLeft(){
		return !orientation.isLeftToRight();
	}

	/** @return	The key that goes towards the start of the line: left, or right for a language written from right to left. */
	public static int keyTowardsStart(){
		return (isRightToLeft()? KeyEvent.VK_RIGHT: KeyEvent.VK_LEFT);
	}

	/** @return	The key that goes towards the end of the line: right, or left for a language written from right to left. */
	public static int keyTowardsEnd(){
		return (isRightToLeft()? KeyEvent.VK_LEFT: KeyEvent.VK_RIGHT);
	}

	/** Marks the component as drawn the same way whatever the language is (maps, time axes, images): it and its content are not mirrored. */
	public static void keepLeftToRight(final JComponent component){
		component.putClientProperty(KEEP_LEFT_TO_RIGHT, Boolean.TRUE);
		component.applyComponentOrientation(ComponentOrientation.LEFT_TO_RIGHT);
	}

	/** Applies the direction to the component and its content, but for what is marked with {@link #keepLeftToRight(JComponent)}. */
	public static void apply(final Component component, final ComponentOrientation direction){
		component.applyComponentOrientation(direction);
		restoreKept(component);
	}


	/**
	 * @param top	The space above.
	 * @param start	The space at the start of the line (on the left for a language written from left to right, on the right for the others).
	 * @param bottom	The space below.
	 * @param end	The space at the end of the line.
	 * @return	An empty border that mirrors with the direction of the component it is set to.
	 */
	public static Border emptyBorder(final int top, final int start, final int bottom, final int end){
		return new EmptyBorder(top, start, bottom, end){
			@Override
			public Insets getBorderInsets(final Component component, final Insets insets){
				final boolean leftToRight = (component == null || component.getComponentOrientation().isLeftToRight());
				insets.top = top;
				insets.bottom = bottom;
				insets.left = (leftToRight? start: end);
				insets.right = (leftToRight? end: start);
				return insets;
			}
		};
	}

	/** @return	A border of one pixel that draws a line at the start of the line (on the left, or on the right for a language written from right to left). */
	public static Border startLineBorder(final Color color){
		return new AbstractBorder(){
			@Override
			public void paintBorder(final Component component, final Graphics g, final int x, final int y, final int width, final int height){
				g.setColor(color);
				g.fillRect((component.getComponentOrientation().isLeftToRight()? x: x + width - 1), y, 1, height);
			}

			@Override
			public Insets getBorderInsets(final Component component, final Insets insets){
				final boolean leftToRight = component.getComponentOrientation().isLeftToRight();
				insets.set(0, (leftToRight? 1: 0), 0, (leftToRight? 0: 1));
				return insets;
			}
		};
	}

	private static void onHierarchyChanged(final HierarchyEvent event){
		if((event.getChangeFlags() & HierarchyEvent.PARENT_CHANGED) == 0 || event.getComponent() != event.getChanged())
			return;

		final Component component = event.getComponent();
		final Container parent = component.getParent();
		//a popup menu has no parent that is part of a window: it takes the direction of the interface
		final ComponentOrientation direction = (parent != null? parent.getComponentOrientation(): orientation);
		if(parent != null || component instanceof JPopupMenu)
			if(component.getComponentOrientation() != direction || component instanceof Container container && hasMismatch(container, direction)){
				apply(component, direction);
				if(component instanceof JComponent jc)
					jc.revalidate();
			}
	}

	private static boolean hasMismatch(final Container container, final ComponentOrientation direction){
		for(final Component child : container.getComponents())
			if(child.getComponentOrientation() != direction || child instanceof Container c && hasMismatch(c, direction))
				return true;
		return false;
	}

	private static void restoreKept(final Component component){
		if(component instanceof JComponent jc && Boolean.TRUE.equals(jc.getClientProperty(KEEP_LEFT_TO_RIGHT))){
			component.applyComponentOrientation(ComponentOrientation.LEFT_TO_RIGHT);
			return;
		}
		if(component instanceof Container container)
			for(final Component child : container.getComponents())
				restoreKept(child);
	}

}
