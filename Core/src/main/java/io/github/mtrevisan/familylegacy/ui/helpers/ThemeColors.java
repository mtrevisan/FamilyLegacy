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

import io.github.mtrevisan.familylegacy.colors.ColorPalette;
import io.github.mtrevisan.familylegacy.colors.ColorRole;
import io.github.mtrevisan.familylegacy.colors.ColorTheme;

import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Font;
import java.awt.font.TextAttribute;
import java.util.Map;
import java.util.function.Supplier;


/**
 * The colours that the code chooses itself (the state of a verdict, a link, the background of a row that differs), so that they
 * read well in the light and in the dark look. They are never constants: each call looks at the look and feel in use, so a window
 * that is opened after the theme was changed gets the right ones. Whatever the colours say is also said by a sign or a word: a colour
 * alone is not enough (colour blindness, a monochrome screen).
 * <p>
 * Anything that the look and feel already has a colour for (text, backgrounds of fields, selection, borders) is taken from
 * {@link UIManager}, not redefined here.
 */
public final class ThemeColors{

	private ThemeColors(){}


	/** What {@link #isDark()} answers, {@code -1} until it is asked: it is asked for every colour that is painted, so it is kept. */
	private static volatile int darkState = -1;

	static{
		//a look and feel that is installed changes the answer
		UIManager.addPropertyChangeListener(event -> {
			if("lookAndFeel".equals(event.getPropertyName()))
				refresh();
		});
	}


	/** @return	Whether the look and feel in use is dark: its panels are darker than half a grey. */
	public static boolean isDark(){
		int state = darkState;
		if(state < 0){
			final Color background = UIManager.getColor("Panel.background");
			state = (background != null && luminance(background) < 0.5? 1: 0);
			darkState = state;
		}
		return (state == 1);
	}

	/** To be called when the colours of the look and feel have changed (a look and feel that is installed does it by itself). */
	public static void refresh(){
		darkState = -1;
	}

	static double luminance(final Color color){
		return (0.299 * color.getRed() + 0.587 * color.getGreen() + 0.114 * color.getBlue()) / 255.;
	}

	private static Color pick(final int light, final int dark){
		return new Color(isDark()? dark: light);
	}


	/** The text of what is right, valid, nothing to fix. */
	public static Color ok(){
		return role(ColorRole.OK);
	}

	/** The text of what is to be looked at. */
	public static Color warning(){
		return role(ColorRole.WARNING);
	}

	/** The text of an error, of what is invalid or overdue. */
	public static Color error(){
		return role(ColorRole.ERROR);
	}

	/** The text of a link (and of what is the current one among several). */
	public static Color link(){
		return role(ColorRole.LINK);
	}

	/**
	 * The colour of a free label (an event type, the owner of a marker: a text of the file, there can be many) from a number that comes from
	 * the label, so that the same label has the same colour everywhere. The standard colours are the ones that the view always computed from
	 * the number (a hue); the other sets give the colour that they chose for the number, among their {@link ColorTheme#CATEGORICAL_COUNT}.
	 *
	 * @param hash	A number that comes from the label.
	 * @param standard	The colour of the standard set, made when it is needed.
	 */
	public static Color label(final int hash, final Supplier<Color> standard){
		return (ColorPalette.current() == ColorTheme.STANDARD? standard.get(): new Color(ColorPalette.categorical(hash)));
	}

	/** @return	The colour of the role in the {@link ColorPalette} in use, for the background of the look and feel in use. */
	public static Color role(final ColorRole role){
		return new Color(ColorPalette.rgb(role, isDark()));
	}

	/** The text of what is secondary: a note, an undone step. */
	public static Color muted(){
		return fromUi("Label.disabledForeground", pick(0x808080, 0x909090));
	}

	/** The colour of a line that separates things. */
	public static Color border(){
		return fromUi("Component.borderColor", fromUi("controlShadow", pick(0xD0D0D0, 0x555555)));
	}

	/** The background of what is typed or edited (instead of white). */
	public static Color field(){
		return fromUi("TextField.background", pick(0xFFFFFF, 0x3C3F41));
	}

	/** The text on the background of {@link #field()} (instead of black). */
	public static Color text(){
		return fromUi("Label.foreground", pick(0x000000, 0xDDDDDD));
	}

	/** The background of the main window, behind the views. */
	public static Color sidebar(){
		return pick(0xFAF9F5, 0x313335);
	}

	/** The background of a panel. */
	public static Color panel(){
		return fromUi("Panel.background", pick(0xEEEEEE, 0x3C3F41));
	}

	/** The background of a table or a list that is not selected. */
	public static Color row(){
		return fromUi("Table.background", pick(0xFFFFFF, 0x3C3F41));
	}

	/** The background of a header (of a table, of a section). */
	public static Color header(){
		return fromUi("TableHeader.background", pick(0xE8EAF0, 0x4B4F54));
	}

	/** The background of a value that differs from the others. */
	public static Color different(){
		return pick(0xFFECB3, 0x5C4A1A);
	}

	/** The background of a value that is missing. */
	public static Color missing(){
		return pick(0xE8E8E8, 0x45484A);
	}

	/** The background of a row of the context (what happened around the person). */
	public static Color contextRow(){
		return pick(0xFAF4E8, 0x3F3A2E);
	}

	/** The background of a row linked to the person. */
	public static Color linkedRow(){
		return pick(0xF6E8CC, 0x54492F);
	}

	/** The background of the selected text or of a selected area. */
	public static Color selection(){
		return fromUi("TextArea.selectionBackground", pick(0xC5DCFF, 0x2F5C8F));
	}

	/** @return	The colour as it is written in HTML ({@code #rrggbb}). */
	public static String hex(final Color color){
		return String.format(java.util.Locale.ROOT, "#%02x%02x%02x", color.getRed(), color.getGreen(), color.getBlue());
	}

	/** @return	The font underlined: a link is not told by its colour alone. */
	public static Font underlined(final Font font){
		return font.deriveFont(Map.of(TextAttribute.UNDERLINE, TextAttribute.UNDERLINE_ON));
	}

	/** @return	The font for fixed-width text, as large as the one of the labels (it follows the font the user chose). */
	public static Font monospaced(){
		final Font label = UIManager.getFont("Label.font");
		return new Font(Font.MONOSPACED, Font.PLAIN, (label != null? label.getSize(): 12));
	}


	private static Color fromUi(final String key, final Color fallback){
		final Color color = UIManager.getColor(key);
		return (color != null? color: fallback);
	}

}
