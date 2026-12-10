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

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;


/**
 * What is wrong with a set of colours: two colours of the same kind that look alike (to normal vision or to who has one of the colour
 * deficiencies asked for), and a colour of a text that cannot be read on its background. It is the check that the sets made by the
 * application pass (see {@code ColorThemeTest}), given to the user who makes a set of their own.
 */
public final class ColorChecks{

	/** From this distance (CIE76) two colours are told at a glance. */
	public static final double APART = 15.;
	/** The pale fills of the boxes are close to the paper: they are told by the text in them too. */
	public static final double APART_PALE = 10.;
	/** The least contrast of a text on its background (WCAG, normal text). */
	public static final double READABLE = 4.5;

	/** The background of the light look and of the dark one (the panels of the dark theme of the application). */
	public static final int LIGHT_BACKGROUND = 0xFFFFFF;
	public static final int DARK_BACKGROUND = 0x3C3F41;


	/** The colours that are shown together, and are compared with each other (the order is the one of the dialog of the custom colours). */
	public enum Group{
		/** What is right, doubtful and wrong. */
		STATES(APART),
		/** The link (read on its background, there is nothing to compare it with). */
		LINK(0.),
		/** The bars of the timelines. */
		TRACKS(APART),
		/** The boxes of the charts. */
		BOXES(APART_PALE),
		/** The backgrounds of what is compared in the comparison of two records: they are told by a sign too. */
		DIFFERENCES(APART_PALE),
		/** The bands of the attributes in the strip of the lives. */
		ATTRIBUTES(APART),
		/** The circles of the graph of the kinship. */
		FAN(APART),
		/** The padlock of a restricted and of a confidential record. */
		PRIVACY(APART),
		/** Marks that are alone (nothing to tell apart from). */
		MARKS(0.),
		/** The free labels (the roles of a membership, the types of an event). */
		ROLES(APART);


		private final double minimum;


		Group(final double minimum){
			this.minimum = minimum;
		}


		/** @return	The least distance between two colours of the group, {@code 0} if they are not compared. */
		public double minimum(){
			return minimum;
		}
	}

	public enum Kind{
		/** Two colours of a group look alike. */
		TOO_CLOSE,
		/** A text colour does not read on its background. */
		UNREADABLE
	}

	/**
	 * @param kind	What is wrong.
	 * @param group	The group of the colours (for a text that is not readable, the group of the colour).
	 * @param dark	Whether it is for a dark background.
	 * @param first	The role (its name) or, for a free label, {@code ROLE_n} with n from 1.
	 * @param second	The other colour ({@code null} for an unreadable one).
	 * @param deficiency	The deficiency the colours look alike with, {@code null} for normal vision.
	 * @param value	The distance of the two colours (CIE76) or the contrast with the background.
	 */
	public record Problem(Kind kind, Group group, boolean dark, String first, String second, ColorVisionDeficiency deficiency, double value){}


	private ColorChecks(){}


	/**
	 * @param colors	The colours to check.
	 * @param deficiencies	The deficiencies to look at besides normal vision (which is always looked at).
	 * @return	The problems: none if the set is fine.
	 */
	public static List<Problem> check(final CustomColors colors, final Collection<ColorVisionDeficiency> deficiencies){
		final List<Problem> problems = new ArrayList<>();
		final List<ColorVisionDeficiency> views = new ArrayList<>();
		views.add(null);
		views.addAll(deficiencies);

		for(final Group group : Group.values()){
			if(group == Group.ROLES)
				continue;

			final List<ColorRole> roles = rolesOf(group);
			//a group has colours for a dark background only if its roles have them
			final boolean hasDark = roles.stream().anyMatch(ColorRole::hasDarkValue);
			for(final boolean dark : (hasDark? new boolean[]{false, true}: new boolean[]{false})){
				for(final ColorRole role : roles)
					if(role.isText())
						unreadable(problems, group, dark, role, colors.rgb(role, dark), (dark? DARK_BACKGROUND: LIGHT_BACKGROUND));
				if(group.minimum() > 0.)
					compare(problems, group, dark, roles, colors, group.minimum(), views);
			}
		}
		//the label of the bar of a life is white on it
		unreadable(problems, Group.TRACKS, false, ColorRole.TRACK_LIFESPAN, colors.rgb(ColorRole.TRACK_LIFESPAN, false), 0xFFFFFF);

		final List<String> names = new ArrayList<>();
		final List<Integer> labels = new ArrayList<>();
		for(int i = 0; i < ColorTheme.CATEGORICAL_COUNT; i ++){
			names.add("ROLE_" + (i + 1));
			labels.add(colors.categorical(i));
		}
		compareColors(problems, Group.ROLES, false, names, labels, Group.ROLES.minimum(), views);
		return problems;
	}

	/** @return	The roles of the group, in the order they are declared. */
	public static List<ColorRole> rolesOf(final Group group){
		final List<ColorRole> roles = new ArrayList<>();
		for(final ColorRole role : ColorRole.values())
			if(role.group() == group)
				roles.add(role);
		return roles;
	}


	private static void compare(final List<Problem> problems, final Group group, final boolean dark, final List<ColorRole> roles,
			final CustomColors colors, final double minimum, final List<ColorVisionDeficiency> views){
		final List<String> names = new ArrayList<>();
		final List<Integer> values = new ArrayList<>();
		for(final ColorRole role : roles){
			names.add(role.name());
			values.add(colors.rgb(role, dark));
		}
		compareColors(problems, group, dark, names, values, minimum, views);
	}

	private static void compareColors(final List<Problem> problems, final Group group, final boolean dark, final List<String> names,
			final List<Integer> values, final double minimum, final List<ColorVisionDeficiency> views){
		for(int i = 0; i < values.size(); i ++)
			for(int j = i + 1; j < values.size(); j ++)
				for(final ColorVisionDeficiency view : views){
					final double distance = (view == null? ColorMetrics.distance(values.get(i), values.get(j))
						: ColorMetrics.distance(values.get(i), values.get(j), view));
					if(distance < minimum)
						problems.add(new Problem(Kind.TOO_CLOSE, group, dark, names.get(i), names.get(j), view, distance));
				}
	}

	private static void unreadable(final List<Problem> problems, final Group group, final boolean dark, final ColorRole role, final int rgb,
			final int background){
		final double contrast = ColorMetrics.contrast(rgb, background);
		if(contrast < READABLE)
			problems.add(new Problem(Kind.UNREADABLE, group, dark, role.name(), null, null, contrast));
	}

}
