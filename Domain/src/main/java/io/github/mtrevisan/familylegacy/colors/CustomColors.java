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

import org.apache.commons.lang3.StringUtils;

import java.util.Objects;


/**
 * The colours of the set that the user makes ({@link ColorTheme#CUSTOM}): a value for each {@link ColorRole} (for a light and, where the
 * role has one of its own, for a dark background) and the {@link ColorTheme#CATEGORICAL_COUNT} colours of the free labels. It starts as a
 * copy of one of the other sets and is saved as a line of text, so it can be kept in the preferences.
 * <p>
 * An object of this class is the one that is edited; the one in use is {@link #current()}, a copy that is replaced as a whole.
 */
public final class CustomColors{

	private static final String CATEGORICAL_KEY = "CATEGORICAL";
	private static final char ENTRY_SEPARATOR = ';';
	private static final char VALUE_SEPARATOR = '/';
	private static final char LIST_SEPARATOR = ',';

	private static volatile CustomColors current = from(ColorTheme.STANDARD);


	/** Light and dark value of each role, in the order of {@link ColorRole#values()}. */
	private final int[] roles = new int[ColorRole.values().length * 2];
	private final int[] categorical = new int[ColorTheme.CATEGORICAL_COUNT];


	private CustomColors(){}


	/** @return	The colours of the custom set in use (a copy of the standard set until the user makes one). */
	public static CustomColors current(){
		return current;
	}

	/** Makes the colours the ones in use: a copy is kept, later changes to the argument do not touch it. */
	public static void use(final CustomColors colors){
		current = Objects.requireNonNull(colors, "colors").copy();
	}

	/**
	 * @param theme	The set to start from ({@link ColorTheme#CUSTOM} is the custom set in use).
	 * @return	A copy of the colours of the set.
	 */
	public static CustomColors from(final ColorTheme theme){
		if(theme == ColorTheme.CUSTOM)
			return current.copy();

		final CustomColors colors = new CustomColors();
		for(final ColorRole role : ColorRole.values()){
			colors.roles[role.ordinal() * 2] = theme.rgb(role, false);
			colors.roles[role.ordinal() * 2 + 1] = theme.rgb(role, true);
		}
		for(int i = 0; i < colors.categorical.length; i ++)
			colors.categorical[i] = theme.categorical(i);
		return colors;
	}

	/** Replaces all the colours with the ones of the other set. */
	public void assign(final CustomColors other){
		System.arraycopy(other.roles, 0, roles, 0, roles.length);
		System.arraycopy(other.categorical, 0, categorical, 0, categorical.length);
	}

	public CustomColors copy(){
		final CustomColors copy = new CustomColors();
		System.arraycopy(roles, 0, copy.roles, 0, roles.length);
		System.arraycopy(categorical, 0, copy.categorical, 0, categorical.length);
		return copy;
	}


	/**
	 * @param role	The role.
	 * @param dark	Whether the background is dark (the same colour for the roles that have only one).
	 * @return	The colour, {@code 0xRRGGBB}.
	 */
	public int rgb(final ColorRole role, final boolean dark){
		return roles[role.ordinal() * 2 + (dark && role.hasDarkValue()? 1: 0)];
	}

	/** Sets the colour of the role; a role that has only one colour takes it for a light and for a dark background. */
	public void set(final ColorRole role, final boolean dark, final int rgb){
		final int color = rgb & 0xFFFFFF;
		if(role.hasDarkValue())
			roles[role.ordinal() * 2 + (dark? 1: 0)] = color;
		else{
			roles[role.ordinal() * 2] = color;
			roles[role.ordinal() * 2 + 1] = color;
		}
	}

	/** @return	The colour of a free label, {@code 0xRRGGBB}. */
	public int categorical(final int index){
		return categorical[Math.floorMod(index, categorical.length)];
	}

	public void setCategorical(final int index, final int rgb){
		categorical[Math.floorMod(index, categorical.length)] = rgb & 0xFFFFFF;
	}


	/** @return	The colours as a line of text, to be kept in the preferences: {@code ROLE=light/dark;...;CATEGORICAL=rrggbb,rrggbb,...}. */
	public String toText(){
		final StringBuilder text = new StringBuilder();
		for(final ColorRole role : ColorRole.values())
			text.append(role.name()).append('=').append(hex(roles[role.ordinal() * 2])).append(VALUE_SEPARATOR)
				.append(hex(roles[role.ordinal() * 2 + 1])).append(ENTRY_SEPARATOR);
		text.append(CATEGORICAL_KEY).append('=');
		for(int i = 0; i < categorical.length; i ++){
			if(i > 0)
				text.append(LIST_SEPARATOR);
			text.append(hex(categorical[i]));
		}
		return text.toString();
	}

	/**
	 * @param text	What {@link #toText()} wrote ({@code null}, empty or damaged: what cannot be read is left as in the standard set).
	 * @return	The colours.
	 */
	public static CustomColors fromText(final String text){
		final CustomColors colors = from(ColorTheme.STANDARD);
		if(StringUtils.isBlank(text))
			return colors;

		for(final String entry : StringUtils.split(text, ENTRY_SEPARATOR)){
			final String key = StringUtils.substringBefore(entry, "=").strip();
			final String value = StringUtils.substringAfter(entry, "=").strip();
			if(CATEGORICAL_KEY.equals(key)){
				final String[] parts = StringUtils.split(value, LIST_SEPARATOR);
				for(int i = 0; i < Math.min(parts.length, colors.categorical.length); i ++)
					colors.categorical[i] = parse(parts[i], colors.categorical[i]);
				continue;
			}

			final ColorRole role = roleOf(key);
			if(role == null)
				continue;

			final String[] values = StringUtils.split(value, VALUE_SEPARATOR);
			if(values.length > 0)
				colors.roles[role.ordinal() * 2] = parse(values[0], colors.roles[role.ordinal() * 2]);
			if(values.length > 1)
				colors.roles[role.ordinal() * 2 + 1] = parse(values[1], colors.roles[role.ordinal() * 2 + 1]);
		}
		return colors;
	}

	@Override
	public boolean equals(final Object other){
		return (other instanceof CustomColors colors && java.util.Arrays.equals(roles, colors.roles)
			&& java.util.Arrays.equals(categorical, colors.categorical));
	}

	@Override
	public int hashCode(){
		return 31 * java.util.Arrays.hashCode(roles) + java.util.Arrays.hashCode(categorical);
	}


	private static ColorRole roleOf(final String name){
		for(final ColorRole role : ColorRole.values())
			if(role.name().equals(name))
				return role;
		return null;
	}

	private static String hex(final int rgb){
		return String.format(java.util.Locale.ROOT, "%06X", rgb & 0xFFFFFF);
	}

	private static int parse(final String hex, final int fallback){
		final String text = hex.strip();
		if(text.length() != 6)
			return fallback;

		try{
			return Integer.parseInt(text, 16);
		}
		catch(final NumberFormatException ignored){
			return fallback;
		}
	}

}
