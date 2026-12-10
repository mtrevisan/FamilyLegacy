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
package io.github.mtrevisan.familylegacy.ui.preferences;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;
import io.github.mtrevisan.familylegacy.colors.ColorPalette;
import io.github.mtrevisan.familylegacy.colors.ColorTheme;
import io.github.mtrevisan.familylegacy.colors.CustomColors;
import io.github.mtrevisan.familylegacy.preferences.AppPreferences;
import io.github.mtrevisan.familylegacy.ui.helpers.ComboWidthFitter;
import io.github.mtrevisan.familylegacy.ui.helpers.ThemeColors;

import javax.swing.UIDefaults;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.BorderUIResource;
import java.util.ArrayList;
import java.util.Map;


/**
 * The light and the dark look of the application. The light one is the look and feel of the operating system, as the application
 * always had; the dark one is FlatLaf's. The choice is kept in the preferences and applied when the application starts.
 */
public final class ThemeManager{

	private static final String[] MENU_KEY_PREFIXES = {"MenuBar", "MenuItem", "Menu.", "MenuUI", "CheckBoxMenuItem", "RadioButtonMenuItem",
		"PopupMenu"};


	private static final int CELL_PADDING = 5;


	private ThemeManager(){}


	/**
	 * On some machines (other video card or scaling) the Windows look and feel measures menu text, accelerators and submenu arrow narrower
	 * than it paints them, so the accelerator overlaps the text and the arrow is glued to the border of the menu. The menu components
	 * of FlatLaf (light) measure and paint with the same metrics, so their delegates and defaults replace the Windows ones for the menus
	 * (the rest of the application keeps the look of the operating system).
	 */
	private static void useConsistentMenus(){
		final UIDefaults flat = new FlatLightLaf().getDefaults();
		//the raw entries are copied (lazy values are not evaluated here): FlatLaf's borders read other menu keys from the UIManager when
		//they are built, and that works only once all the keys are in place
		for(final Map.Entry<Object, Object> entry : new ArrayList<>(flat.entrySet()))
			if(entry.getKey() instanceof String name && isMenuKey(name))
				UIManager.put(name, entry.getValue());

		//the check icon of the Windows menus has no counterpart in FlatLaf: left in place, FlatLaf paints a small square over the first
		//letter of the menu that is open (it takes the icon for a check mark of a selected item); a null in the user table would fall back
		//to the Windows value, so it is removed from the table of the look and feel itself
		final UIDefaults windows = UIManager.getLookAndFeelDefaults();
		for(final String name : new ArrayList<>(windows.keySet().stream().filter(String.class::isInstance).map(String.class::cast).toList()))
			if(name.endsWith(".checkIcon") && isMenuKey(name) && !flat.containsKey(name))
				windows.put(name, null);
	}

	/**
	 * The Windows look and feel gives the cells of a table a one pixel margin, so the text touches the grid lines (and right-aligned
	 * numbers touch the next column). A horizontal padding is added to the borders every default cell renderer uses (FlatLaf has its own).
	 */
	private static void useCellPadding(){
		final Border padding = new EmptyBorder(0, CELL_PADDING, 0, CELL_PADDING);
		UIManager.put("Table.cellNoFocusBorder", new BorderUIResource(new EmptyBorder(1, CELL_PADDING + 1, 1, CELL_PADDING + 1)));
		final Border focus = UIManager.getBorder("Table.focusCellHighlightBorder");
		UIManager.put("Table.focusCellHighlightBorder", new BorderUIResource(focus != null
			? new CompoundBorder(focus, padding)
			: new EmptyBorder(1, CELL_PADDING + 1, 1, CELL_PADDING + 1)));
	}

	private static boolean isMenuKey(final String name){
		for(final String prefix : MENU_KEY_PREFIXES)
			if(name.startsWith(prefix))
				return true;
		return false;
	}


	/** @return	The mode that is saved ({@link ThemeMode#SYSTEM} if the user never chose one). */
	public static ThemeMode savedMode(){
		return ThemeMode.fromName(AppPreferences.getInstance().themeName());
	}

	/** Installs the look and feel of the saved mode and the saved colours, before any window is created. */
	public static void applySaved(){
		CustomColors.use(savedCustomColors());
		ColorPalette.use(savedColorTheme());
		install(savedMode());
	}

	/** @return	The colours of the set that the user made (the standard ones if there are none). */
	public static CustomColors savedCustomColors(){
		return CustomColors.fromText(AppPreferences.getInstance().customColors());
	}

	/** Saves the colours of the set that the user made, to be used when the application starts. */
	public static void saveCustomColors(final CustomColors colors){
		AppPreferences.getInstance().setCustomColors(colors.toText());
	}

	/** @return	The set of colours that is saved ({@link ColorTheme#STANDARD} if the user never chose one). */
	public static ColorTheme savedColorTheme(){
		return ColorTheme.fromName(AppPreferences.getInstance().colorThemeName());
	}

	/** Saves the set of colours, to be used when the application starts (the views take their colours when they are built). */
	public static void saveColorTheme(final ColorTheme theme){
		AppPreferences.getInstance().setColorThemeName(theme.name());
	}

	/**
	 * Saves the mode, to be applied when the application starts. The look and feel is not changed under the windows that are open: the
	 * views keep colours that they took when they were built, so the application is restarted (see {@code AppearanceMenu}).
	 */
	public static void save(final ThemeMode mode){
		AppPreferences.getInstance().setThemeName(mode.name());
	}

	/** @return	Whether the mode is shown dark (the system mode is the one of the operating system). */
	static boolean isDark(final ThemeMode mode){
		return (mode == ThemeMode.DARK || mode == ThemeMode.SYSTEM && SystemTheme.isDark());
	}


	private static void install(final ThemeMode mode){
		try{
			if(isDark(mode))
				UIManager.setLookAndFeel(new FlatDarkLaf());
			else{
				UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
				useConsistentMenus();
				useCellPadding();
			}
		}
		catch(final Exception ignored){
			//the look and feel in use stays
		}
		finally{
			ThemeColors.refresh();
			ComboWidthFitter.install();
		}
	}

}
