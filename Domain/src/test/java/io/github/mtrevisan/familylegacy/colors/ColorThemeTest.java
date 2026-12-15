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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import io.github.mtrevisan.familylegacy.StaticStateExtension;

import java.util.ArrayList;
import java.util.List;


/**
 * The sets of colours for a colour deficiency must keep the colours of the same kind apart for who has it: this is checked with a
 * simulation of the deficiency, not by looking at the numbers.
 */
@ExtendWith(StaticStateExtension.class)
class ColorThemeTest{

	/** The backgrounds of the light look and of the dark one (the panels of the dark theme of the application). */
	private static final int LIGHT_BACKGROUND = 0xFFFFFF;
	private static final int DARK_BACKGROUND = 0x3C3F41;
	/** From this distance (CIE76) two colours are told at a glance. */
	private static final double APART = 15.;
	/** The pale fills of the boxes are close to the paper: they are told by the text in them too. */
	private static final double APART_PALE = 10.;
	private static final double READABLE = 4.5;


	@AfterEach
	void restore(){
		ColorPalette.use(ColorTheme.STANDARD);
	}


	@Test
	void everySetIsReadableOnTheBackgrounds(){
		for(final ColorTheme theme : new ColorTheme[]{ColorTheme.STANDARD, ColorTheme.RED_GREEN, ColorTheme.BLUE_YELLOW}){
			final List<ColorChecks.Problem> problems = ColorChecks.check(CustomColors.from(theme), theme.protectedAgainst());
			Assertions.assertTrue(problems.isEmpty(), theme + ": " + problems);
		}
	}

	@Test
	void standardKeepsTheColoursTheApplicationAlwaysHad(){
		Assertions.assertEquals(0x4678BE, ColorTheme.STANDARD.rgb(ColorRole.TRACK_EVENT, false));
		Assertions.assertEquals(0xB00020, ColorTheme.STANDARD.rgb(ColorRole.ERROR, false));
		Assertions.assertEquals(0xFF8986, ColorTheme.STANDARD.rgb(ColorRole.ERROR, true));
		Assertions.assertEquals(0xDBE8F7, ColorTheme.STANDARD.rgb(ColorRole.SEX_MALE, false));
		Assertions.assertEquals(0xC8643C, ColorTheme.STANDARD.categorical(1));
		//the colours that the views computed themselves before they were roles
		Assertions.assertEquals(0xF9D6D5, ColorTheme.STANDARD.rgb(ColorRole.DIFF_CONFLICT, false));
		Assertions.assertEquals(0x5A2A29, ColorTheme.STANDARD.rgb(ColorRole.DIFF_CONFLICT, true));
		Assertions.assertEquals(0xB07028, ColorTheme.STANDARD.rgb(ColorRole.FAN_SUBJECT, false));
		Assertions.assertEquals(0xC62828, ColorTheme.STANDARD.rgb(ColorRole.PRIVACY_CONFIDENTIAL, false));
		Assertions.assertEquals(0x78AADC, ColorTheme.STANDARD.rgb(ColorRole.ATTRIBUTE_PLACE, false));
	}

	@Test
	void theNameOfAThemeIsFoundAndAnUnknownOneIsTheStandard(){
		for(final ColorTheme theme : ColorTheme.values())
			Assertions.assertSame(theme, ColorTheme.fromName(theme.name()));
		Assertions.assertSame(ColorTheme.RED_GREEN, ColorTheme.fromName(" red_green "));
		Assertions.assertSame(ColorTheme.STANDARD, ColorTheme.fromName(null));
		Assertions.assertSame(ColorTheme.STANDARD, ColorTheme.fromName("rainbow"));
	}

	@Test
	void theCategoricalColoursGoRound(){
		for(final ColorTheme theme : ColorTheme.values()){
			Assertions.assertEquals(theme.categorical(0), theme.categorical(ColorTheme.CATEGORICAL_COUNT));
			Assertions.assertEquals(theme.categorical(ColorTheme.CATEGORICAL_COUNT - 1), theme.categorical(-1));
		}
	}

	@Test
	void theColourInUseIsWrittenAsHex(){
		ColorPalette.use(ColorTheme.RED_GREEN);
		Assertions.assertEquals("#a3154a", ColorPalette.hex(ColorRole.ERROR));
		Assertions.assertEquals("#00007f", ColorPalette.hex(0x7F));
		ColorPalette.use(ColorTheme.STANDARD);
		Assertions.assertEquals("#b00020", ColorPalette.hex(ColorRole.ERROR));
	}

	@Test
	void theStatesAreToldApartAndReadable(){
		for(final ColorTheme theme : ColorTheme.values()){
			if(theme.protectedAgainst().isEmpty())
				continue;

			for(final boolean dark : new boolean[]{false, true}){
				final int background = (dark? DARK_BACKGROUND: LIGHT_BACKGROUND);
				final List<Integer> states = List.of(theme.rgb(ColorRole.OK, dark), theme.rgb(ColorRole.WARNING, dark),
					theme.rgb(ColorRole.ERROR, dark));
				assertApart(theme, "states " + (dark? "dark": "light"), states, APART);
				for(final ColorRole role : List.of(ColorRole.OK, ColorRole.WARNING, ColorRole.ERROR, ColorRole.LINK))
					Assertions.assertTrue(ColorMetrics.contrast(theme.rgb(role, dark), background) >= READABLE,
						theme + " " + role + (dark? " dark": " light") + " is not readable");
			}
		}
	}

	@Test
	void theBarsOfTheTimelinesAreToldApart(){
		for(final ColorTheme theme : ColorTheme.values()){
			if(theme.protectedAgainst().isEmpty())
				continue;

			assertApart(theme, "tracks", List.of(theme.rgb(ColorRole.TRACK_LIFESPAN, false), theme.rgb(ColorRole.TRACK_EVENT, false),
				theme.rgb(ColorRole.TRACK_ATTRIBUTE, false), theme.rgb(ColorRole.TRACK_CONTEXT, false),
				theme.rgb(ColorRole.TRACK_NO_ROLE, false)), APART);
			//the label of the lifespan bar is white on it
			Assertions.assertTrue(ColorMetrics.contrast(theme.rgb(ColorRole.TRACK_LIFESPAN, false), 0xFFFFFF) >= READABLE);
		}
	}

	@Test
	void theRolesOfAMembershipAreToldApart(){
		for(final ColorTheme theme : ColorTheme.values()){
			if(theme.protectedAgainst().isEmpty())
				continue;

			final List<Integer> colours = new ArrayList<>();
			for(int i = 0; i < ColorTheme.CATEGORICAL_COUNT; i ++)
				colours.add(theme.categorical(i));
			assertApart(theme, "roles", colours, APART);
		}
	}

	@Test
	void theBoxesOfTheChartsAreToldApart(){
		for(final ColorTheme theme : ColorTheme.values()){
			if(theme.protectedAgainst().isEmpty())
				continue;

			assertApart(theme, "boxes", List.of(theme.rgb(ColorRole.SEX_MALE, false), theme.rgb(ColorRole.SEX_FEMALE, false),
				theme.rgb(ColorRole.SEX_UNKNOWN, false)), APART_PALE);
		}
	}

	@Test
	void aSimulationOfTheDeficiencyIsTheIdentityForGreys(){
		for(final ColorVisionDeficiency deficiency : ColorVisionDeficiency.values())
			for(final int grey : new int[]{0x000000, 0x808080, 0xFFFFFF}){
				final int seen = deficiency.simulate(grey);
				Assertions.assertTrue(ColorMetrics.distance(grey, seen) < 3., deficiency + " changes the grey " + Integer.toHexString(grey));
			}
	}

	@Test
	void theStandardGreenAndRedAreConfusedWithRedGreenBlindness(){
		//this is what the sets for a deficiency are for
		final double standard = ColorMetrics.distance(ColorTheme.STANDARD.rgb(ColorRole.OK, false),
			ColorTheme.STANDARD.rgb(ColorRole.ERROR, false), ColorVisionDeficiency.DEUTERANOPIA);
		Assertions.assertTrue(standard < 5., "the standard green and red are " + standard + " apart for a deuteranope");
	}


	/** The colours are told apart with normal vision and with every deficiency the theme is made for. */
	private static void assertApart(final ColorTheme theme, final String what, final List<Integer> colours, final double minimum){
		for(int i = 0; i < colours.size(); i ++)
			for(int j = i + 1; j < colours.size(); j ++){
				Assertions.assertTrue(ColorMetrics.distance(colours.get(i), colours.get(j)) >= minimum,
					theme + " " + what + " " + i + " and " + j + " look alike");
				for(final ColorVisionDeficiency deficiency : theme.protectedAgainst())
					Assertions.assertTrue(ColorMetrics.distance(colours.get(i), colours.get(j), deficiency) >= minimum,
						theme + " " + what + " " + i + " and " + j + " look alike with " + deficiency);
			}
	}

}
