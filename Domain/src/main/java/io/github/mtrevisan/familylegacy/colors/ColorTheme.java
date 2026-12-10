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
package io.github.mtrevisan.familylegacy.colors;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;


/**
 * The colours that the application gives to what it means (see {@link ColorRole}), in three sets, and a fourth that the user makes: the standard one, and two that keep
 * their colours apart for who confuses red with green (the commonest case) or blue with yellow. They are not a filter over the standard
 * colours: the colours were chosen so that the ones of the same kind (the states, the bars of a timeline, the roles) stay at a distance
 * that a person with that deficiency sees, and {@code ColorThemeTest} checks it with a simulation of the deficiency.
 * <p>
 * Whatever the colour says is also said by a sign or a word where the application can write one: a theme helps, it is not the only help.
 */
public enum ColorTheme{

	/** The colours the application always had. */
	STANDARD(EnumSet.noneOf(ColorVisionDeficiency.class), new int[]{
		0x4678BE, 0xC8643C, 0x50965A, 0x965AAA, 0xBEA032, 0x3C96A0, 0xBE506E, 0x6E6EBE, 0x8C6E46, 0xD282A0, 0x64AAC8, 0x788232}),
	/** For protanopia and deuteranopia (red-green): the states go from blue to amber to wine, and the bars differ in lightness too. */
	RED_GREEN(EnumSet.of(ColorVisionDeficiency.PROTANOPIA, ColorVisionDeficiency.DEUTERANOPIA), new int[]{
		0x0072B2, 0xB4B41E, 0x1E693C, 0x5A2DF0, 0x2DC3C3, 0x69C378, 0x78781E, 0x2D6978, 0x3C78F0, 0x69B4F0, 0x5AA587, 0x2D96B4}),
	/** For tritanopia (blue-yellow): the states go from teal to ochre to crimson, and the blues are kept away from the greens. */
	BLUE_YELLOW(EnumSet.of(ColorVisionDeficiency.TRITANOPIA), new int[]{
		0x0072B2, 0xF01E1E, 0xC31EF0, 0xB4B41E, 0xF02DB4, 0x784BB4, 0xE1961E, 0x874B2D, 0x1EC31E, 0xB41E3C, 0xA5A5F0, 0xD287E1}),
	/** The colours the user chose (see {@link CustomColors}); until they do, the ones of the standard set. */
	CUSTOM(EnumSet.noneOf(ColorVisionDeficiency.class), null);


	/** How many colours {@link #categorical(int)} has. */
	public static final int CATEGORICAL_COUNT = 12;


	private final Set<ColorVisionDeficiency> protectedAgainst;
	private final int[] categorical;


	ColorTheme(final Set<ColorVisionDeficiency> protectedAgainst, final int[] categorical){
		this.protectedAgainst = Collections.unmodifiableSet(protectedAgainst);
		this.categorical = categorical;
	}


	/** @return	The deficiencies this theme is made for (none for the standard one). */
	public Set<ColorVisionDeficiency> protectedAgainst(){
		return protectedAgainst;
	}

	/**
	 * @param role	The role.
	 * @param dark	Whether the background is dark.
	 * @return	The colour of the role in this theme, {@code 0xRRGGBB}.
	 */
	public int rgb(final ColorRole role, final boolean dark){
		return (this == CUSTOM? CustomColors.current().rgb(role, dark): role.rgb(this, dark));
	}

	/**
	 * The colour of a free label (the role of a membership: a text of the file, there can be many): the first ones are the farthest
	 * apart, so the first roles of a file are the easiest to tell.
	 *
	 * @param index	Any number: it goes round after {@link #CATEGORICAL_COUNT} colours.
	 * @return	The colour, {@code 0xRRGGBB}.
	 */
	public int categorical(final int index){
		return (this == CUSTOM? CustomColors.current().categorical(index): categorical[Math.floorMod(index, CATEGORICAL_COUNT)]);
	}

	/** @return	The theme of the name ({@code null} or unknown: {@link #STANDARD}). */
	public static ColorTheme fromName(final String name){
		if(name != null)
			for(final ColorTheme theme : values())
				if(theme.name().equalsIgnoreCase(name.strip().toUpperCase(Locale.ROOT)))
					return theme;
		return STANDARD;
	}

}
