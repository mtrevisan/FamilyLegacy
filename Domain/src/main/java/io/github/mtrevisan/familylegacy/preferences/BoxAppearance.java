/**
 * Copyright (c) 2020-2022 Mauro Trevisan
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
package io.github.mtrevisan.familylegacy.preferences;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;


/**
 * What a box of the tree shows (<b>Settings &gt; Appearance &gt; Boxes...</b>): the same choice for the individuals and the groups, the
 * primary and the secondary boxes. It is a view preference, kept in the user preferences and never in the genealogy.
 *
 * @param density	How much text a box has.
 * @param photo	Whether the box has the photo (or the placeholder) of the individual or the group.
 * @param occupation	Whether the box of an individual says the occupation, with the standard density (the detailed one always does, the
 * 	compact one never).
 * @param age	Whether the box of an individual says the age at death, with the standard density (the detailed one always does, the
 * 	compact one never).
 * @param id	Whether the box of an individual says its identifier, with the standard density (the detailed one always does, the compact
 * 	one never).
 * @param sex	Whether the box of an individual says the sex as a symbol, with the standard density (the detailed one always does, the
 * 	compact one never).
 * @param sexColor	Whether the box of an individual is blue for a man and pink for a woman (grey when the sex is not known).
 */
public record BoxAppearance(Density density, boolean photo, boolean occupation, boolean age, boolean id, boolean sex, boolean sexColor){

	/** How much text a box has. */
	public enum Density{
		/** The name only. */
		COMPACT,
		/** The name and the years of life (of the type, for a group). */
		STANDARD,
		/** The name, the years of life with the age, the occupation, the identifier and the sex. */
		DETAILED
	}


	/** What a box shows when nothing was chosen. */
	public static final BoxAppearance DEFAULT = new BoxAppearance(Density.STANDARD, true, false, true, false, false, false);

	static final String KEY_DENSITY = "box.density";
	static final String KEY_PHOTO = "box.photo";
	static final String KEY_OCCUPATION = "box.occupation";
	static final String KEY_AGE = "box.age";
	static final String KEY_ID = "box.id";
	static final String KEY_SEX = "box.sex";
	static final String KEY_SEX_COLOR = "box.sex_color";

	private static final List<Runnable> LISTENERS = new CopyOnWriteArrayList<>();

	private static volatile BoxAppearance current = load();


	public BoxAppearance{
		Objects.requireNonNull(density, "density");
	}

	/** The choices of the content, the photo, the occupation and the age, with no identifier and no sex. */
	public BoxAppearance(final Density density, final boolean photo, final boolean occupation, final boolean age){
		this(density, photo, occupation, age, false, false, false);
	}

	/** The choices of the content, the photo, the occupation, the age, the identifier and the sex, with the box in grey. */
	public BoxAppearance(final Density density, final boolean photo, final boolean occupation, final boolean age, final boolean id,
			final boolean sex){
		this(density, photo, occupation, age, id, sex, false);
	}


	/** @return	What the boxes show now. */
	public static BoxAppearance current(){
		return current;
	}

	/** Changes what the boxes show, persists the choice in the user preferences, and notifies the listeners (the views are built again). */
	public static void set(final BoxAppearance appearance){
		Objects.requireNonNull(appearance, "appearance");

		if(appearance.equals(current))
			return;

		current = appearance;
		//(one save for the seven keys)
		final Map<String, String> values = new LinkedHashMap<>(8);
		values.put(KEY_DENSITY, appearance.density.name());
		values.put(KEY_PHOTO, String.valueOf(appearance.photo));
		values.put(KEY_OCCUPATION, String.valueOf(appearance.occupation));
		values.put(KEY_AGE, String.valueOf(appearance.age));
		values.put(KEY_ID, String.valueOf(appearance.id));
		values.put(KEY_SEX, String.valueOf(appearance.sex));
		values.put(KEY_SEX_COLOR, String.valueOf(appearance.sexColor));
		AppPreferences.getInstance()
			.setStringValues(values);
		for(final Runnable listener : LISTENERS)
			listener.run();
	}

	/** Registers a listener called when the choice changes, so that the views can be rebuilt. */
	public static void addListener(final Runnable listener){
		LISTENERS.add(Objects.requireNonNull(listener, "listener"));
	}

	public static void removeListener(final Runnable listener){
		LISTENERS.remove(listener);
	}

	private static BoxAppearance load(){
		final AppPreferences preferences = AppPreferences.getInstance();
		Density density;
		try{
			density = Density.valueOf(preferences.stringValue(KEY_DENSITY, DEFAULT.density.name()));
		}
		catch(final IllegalArgumentException ignored){
			density = DEFAULT.density;
		}
		return new BoxAppearance(density,
			Boolean.parseBoolean(preferences.stringValue(KEY_PHOTO, String.valueOf(DEFAULT.photo))),
			Boolean.parseBoolean(preferences.stringValue(KEY_OCCUPATION, String.valueOf(DEFAULT.occupation))),
			Boolean.parseBoolean(preferences.stringValue(KEY_AGE, String.valueOf(DEFAULT.age))),
			Boolean.parseBoolean(preferences.stringValue(KEY_ID, String.valueOf(DEFAULT.id))),
			Boolean.parseBoolean(preferences.stringValue(KEY_SEX, String.valueOf(DEFAULT.sex))),
			Boolean.parseBoolean(preferences.stringValue(KEY_SEX_COLOR, String.valueOf(DEFAULT.sexColor))));
	}


	/** @return	Whether the box has the years of life (the type of a group). */
	public boolean showDates(){
		return (density != Density.COMPACT);
	}

	/** @return	Whether the box of an individual has the occupation. */
	public boolean showOccupation(){
		return (density == Density.DETAILED || occupation && density == Density.STANDARD);
	}

	/** @return	Whether the box of an individual has the identifier. */
	public boolean showId(){
		return (density == Density.DETAILED || id && density == Density.STANDARD);
	}

	/** @return	Whether the box of an individual has the symbol of the sex. */
	public boolean showSex(){
		return (density == Density.DETAILED || sex && density == Density.STANDARD);
	}

	/** @return	Whether the box of an individual has the age at death, next to the years of life. */
	public boolean showAge(){
		return (density == Density.DETAILED || age && density == Density.STANDARD);
	}

}
