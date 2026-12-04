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

import javax.swing.JDialog;
import javax.swing.JFrame;
import java.awt.AWTEvent;
import java.awt.Dimension;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.WindowEvent;
import java.util.prefs.Preferences;


/**
 * The size of the windows. Many dialogs are given a fixed preferred size, chosen on a large screen: on a smaller one (or with a large
 * font) they would be cut off, with the buttons out of reach. Every dialog and frame is therefore fitted to the usable area of its
 * screen (the task bar excluded) when it opens, and gets a minimum size so that it cannot be made too small to be of use.
 * <p>
 * The main window remembers its size, position and maximized state between sessions.
 */
public final class WindowSizing{

	/** The part of the usable screen a window may take: what is left shows that it is a window, not the screen. */
	private static final double MAX_SCREEN_FRACTION = 0.95;
	/** What a window can be made smaller than its content by the user, at the least. */
	private static final Dimension MINIMUM = new Dimension(360, 260);

	private static final String KEY_X = "window.x";
	private static final String KEY_Y = "window.y";
	private static final String KEY_WIDTH = "window.width";
	private static final String KEY_HEIGHT = "window.height";
	private static final String KEY_MAXIMIZED = "window.maximized";

	private static boolean installed;


	private WindowSizing(){}


	/** Fits every dialog and frame, from now on, as it opens. */
	public static void install(){
		if(installed)
			return;

		installed = true;
		Toolkit.getDefaultToolkit()
			.addAWTEventListener(event -> {
				if(event.getID() == WindowEvent.WINDOW_OPENED && event.getSource() instanceof Window window)
					fit(window);
			}, AWTEvent.WINDOW_EVENT_MASK);
	}

	/**
	 * Shrinks the window to the usable area of its screen if it is larger, brings it back inside if it is out, and gives it a
	 * minimum size if it has none. Windows that are not dialogs or frames, undecorated ones (splash, tooltips) and full screen
	 * ones are left as they are.
	 */
	public static void fit(final Window window){
		if(!(window instanceof JDialog || window instanceof JFrame) || !window.isShowing() || isUndecorated(window)
				|| window.getGraphicsConfiguration() == null || isFullScreenOrMaximized(window))
			return;

		final Rectangle usable = usableArea(window.getGraphicsConfiguration());
		final Rectangle fitted = fitted(window.getBounds(), usable);
		if(!fitted.equals(window.getBounds()))
			window.setBounds(fitted);
		if(!window.isMinimumSizeSet())
			window.setMinimumSize(minimumSize(fitted.getSize(), usable));
	}

	/**
	 * @param window	The bounds of the window.
	 * @param usable	The usable area of the screen.
	 * @return	The window no larger than {@value #MAX_SCREEN_FRACTION} of the area, and inside it (the nearest position).
	 */
	static Rectangle fitted(final Rectangle window, final Rectangle usable){
		final int width = Math.min(window.width, (int)(usable.width * MAX_SCREEN_FRACTION));
		final int height = Math.min(window.height, (int)(usable.height * MAX_SCREEN_FRACTION));
		final int x = Math.clamp(window.x, usable.x, usable.x + usable.width - width);
		final int y = Math.clamp(window.y, usable.y, usable.y + usable.height - height);
		return new Rectangle(x, y, width, height);
	}

	/** @return	A minimum size that is never larger than the window, nor than the screen. */
	static Dimension minimumSize(final Dimension current, final Rectangle usable){
		return new Dimension(Math.min(current.width, Math.min(MINIMUM.width, usable.width)),
			Math.min(current.height, Math.min(MINIMUM.height, usable.height)));
	}

	private static boolean isUndecorated(final Window window){
		return (window instanceof JDialog dialog? dialog.isUndecorated(): ((JFrame)window).isUndecorated());
	}

	private static boolean isFullScreenOrMaximized(final Window window){
		return (window instanceof JFrame frame && (frame.getExtendedState() & JFrame.MAXIMIZED_BOTH) != 0);
	}

	private static Rectangle usableArea(final GraphicsConfiguration configuration){
		final Rectangle bounds = configuration.getBounds();
		final Insets insets = Toolkit.getDefaultToolkit()
			.getScreenInsets(configuration);
		return new Rectangle(bounds.x + insets.left, bounds.y + insets.top,
			bounds.width - insets.left - insets.right, bounds.height - insets.top - insets.bottom);
	}


	/**
	 * Puts the frame where it was left at the end of the last session, if that place is still on a screen; otherwise it is left as it is.
	 * From now on the frame keeps track of its place, to be saved by {@link #save(JFrame)}.
	 *
	 * @return	Whether a saved place was applied.
	 */
	public static boolean restore(final JFrame frame){
		if(GraphicsEnvironment.isHeadless())
			return false;

		final Preferences preferences = preferences();
		final int width = preferences.getInt(KEY_WIDTH, 0);
		final int height = preferences.getInt(KEY_HEIGHT, 0);
		track(frame);
		if(width <= 0 || height <= 0)
			return false;

		final Rectangle saved = new Rectangle(preferences.getInt(KEY_X, 0), preferences.getInt(KEY_Y, 0), width, height);
		if(!isOnAScreen(saved, screens()))
			return false;

		frame.setBounds(saved);
		normalBounds = saved;
		if(preferences.getBoolean(KEY_MAXIMIZED, false))
			frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
		return true;
	}

	/** Saves the size, position and maximized state of the frame, to be applied by {@link #restore(JFrame)} at the next start. */
	public static void save(final JFrame frame){
		final Preferences preferences = preferences();
		final Rectangle bounds = (normalBounds != null? normalBounds: frame.getBounds());
		preferences.putInt(KEY_X, bounds.x);
		preferences.putInt(KEY_Y, bounds.y);
		preferences.putInt(KEY_WIDTH, bounds.width);
		preferences.putInt(KEY_HEIGHT, bounds.height);
		preferences.putBoolean(KEY_MAXIMIZED, (frame.getExtendedState() & JFrame.MAXIMIZED_BOTH) != 0);
	}

	/** The bounds of the frame when it is neither maximized nor full screen: the ones to restore. */
	private static Rectangle normalBounds;

	private static void track(final JFrame frame){
		frame.addComponentListener(new ComponentAdapter(){
			@Override
			public void componentResized(final ComponentEvent e){
				remember(frame);
			}

			@Override
			public void componentMoved(final ComponentEvent e){
				remember(frame);
			}
		});
	}

	private static void remember(final JFrame frame){
		if(frame.getExtendedState() == JFrame.NORMAL && !frame.isUndecorated())
			normalBounds = frame.getBounds();
	}

	/** @return	Whether enough of the window is on a screen to be grabbed (a part of the title bar, at least 100x40 pixels of it). */
	static boolean isOnAScreen(final Rectangle window, final Rectangle[] screens){
		for(final Rectangle screen : screens){
			final Rectangle common = screen.intersection(window);
			if(common.width >= 100 && common.height >= 40)
				return true;
		}
		return false;
	}

	private static Rectangle[] screens(){
		final GraphicsDevice[] devices = GraphicsEnvironment.getLocalGraphicsEnvironment()
			.getScreenDevices();
		final Rectangle[] bounds = new Rectangle[devices.length];
		for(int i = 0; i < devices.length; i ++)
			bounds[i] = devices[i].getDefaultConfiguration()
				.getBounds();
		return bounds;
	}

	private static Preferences preferences(){
		return Preferences.userNodeForPackage(WindowSizing.class);
	}

}
