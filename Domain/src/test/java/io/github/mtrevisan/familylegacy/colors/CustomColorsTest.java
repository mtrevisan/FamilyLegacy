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

import java.util.List;
import java.util.Set;


/** The set of colours that the user makes: where it starts from, how it is kept, how it is checked. */
@ExtendWith(StaticStateExtension.class)
class CustomColorsTest{

	@AfterEach
	void restore(){
		CustomColors.use(CustomColors.from(ColorTheme.STANDARD));
		ColorPalette.use(ColorTheme.STANDARD);
	}


	@Test
	void itStartsAsACopyOfAnotherSet(){
		for(final ColorTheme theme : List.of(ColorTheme.STANDARD, ColorTheme.RED_GREEN, ColorTheme.BLUE_YELLOW)){
			final CustomColors colors = CustomColors.from(theme);
			for(final ColorRole role : ColorRole.values()){
				Assertions.assertEquals(theme.rgb(role, false), colors.rgb(role, false), theme + " " + role);
				Assertions.assertEquals(theme.rgb(role, true), colors.rgb(role, true), theme + " " + role);
			}
			for(int i = 0; i < ColorTheme.CATEGORICAL_COUNT; i ++)
				Assertions.assertEquals(theme.categorical(i), colors.categorical(i));
		}
	}

	@Test
	void aRoleWithOneColourTakesItForBothBackgrounds(){
		final CustomColors colors = CustomColors.from(ColorTheme.STANDARD);

		colors.set(ColorRole.TRACK_EVENT, true, 0x123456);
		Assertions.assertEquals(0x123456, colors.rgb(ColorRole.TRACK_EVENT, false));
		Assertions.assertEquals(0x123456, colors.rgb(ColorRole.TRACK_EVENT, true));

		colors.set(ColorRole.ERROR, true, 0xABCDEF);
		Assertions.assertEquals(0xABCDEF, colors.rgb(ColorRole.ERROR, true));
		Assertions.assertEquals(0xB00020, colors.rgb(ColorRole.ERROR, false));
	}

	@Test
	void theColoursAreKeptAsTextAndReadBack(){
		final CustomColors colors = CustomColors.from(ColorTheme.RED_GREEN);
		colors.set(ColorRole.OK, false, 0x010203);
		colors.set(ColorRole.OK, true, 0x040506);
		colors.setCategorical(3, 0x0A0B0C);

		final CustomColors read = CustomColors.fromText(colors.toText());

		Assertions.assertEquals(colors, read);
		Assertions.assertEquals(0x010203, read.rgb(ColorRole.OK, false));
		Assertions.assertEquals(0x040506, read.rgb(ColorRole.OK, true));
		Assertions.assertEquals(0x0A0B0C, read.categorical(3));
	}

	@Test
	void whatCannotBeReadIsLeftAsInTheStandardSet(){
		final CustomColors standard = CustomColors.from(ColorTheme.STANDARD);

		Assertions.assertEquals(standard, CustomColors.fromText(null));
		Assertions.assertEquals(standard, CustomColors.fromText("  "));
		Assertions.assertEquals(standard, CustomColors.fromText("rubbish;;=;OK=;NOPE=112233/445566;CATEGORICAL=zz,12"));

		final CustomColors partly = CustomColors.fromText("OK=zzzzzz/102030;ERROR=ff0000;CATEGORICAL=000001,xyz,000003");
		Assertions.assertEquals(standard.rgb(ColorRole.OK, false), partly.rgb(ColorRole.OK, false));
		Assertions.assertEquals(0x102030, partly.rgb(ColorRole.OK, true));
		Assertions.assertEquals(0xFF0000, partly.rgb(ColorRole.ERROR, false));
		Assertions.assertEquals(standard.rgb(ColorRole.ERROR, true), partly.rgb(ColorRole.ERROR, true));
		Assertions.assertEquals(0x000001, partly.categorical(0));
		Assertions.assertEquals(standard.categorical(1), partly.categorical(1));
		Assertions.assertEquals(0x000003, partly.categorical(2));
	}

	@Test
	void theCustomThemeUsesTheColoursInUseAndAKeptCopy(){
		final CustomColors colors = CustomColors.from(ColorTheme.STANDARD);
		colors.set(ColorRole.OK, false, 0x00FF00);
		colors.setCategorical(0, 0xFF00FF);
		CustomColors.use(colors);
		//what is changed afterwards in the object that was given does not reach the colours in use
		colors.set(ColorRole.OK, false, 0x112233);

		ColorPalette.use(ColorTheme.CUSTOM);
		Assertions.assertEquals(0x00FF00, ColorPalette.rgb(ColorRole.OK));
		Assertions.assertEquals("#00ff00", ColorPalette.hex(ColorRole.OK));
		Assertions.assertEquals(0xFF00FF, ColorPalette.categorical(0));
		Assertions.assertEquals(0xFF00FF, ColorPalette.categorical(ColorTheme.CATEGORICAL_COUNT));
		Assertions.assertSame(ColorTheme.CUSTOM, ColorTheme.fromName("custom"));
	}

	@Test
	void theSetsOfTheApplicationPassTheCheckForTheirDeficiencies(){
		for(final ColorTheme theme : List.of(ColorTheme.RED_GREEN, ColorTheme.BLUE_YELLOW))
			Assertions.assertEquals(List.of(), ColorChecks.check(CustomColors.from(theme), theme.protectedAgainst()), theme.name());
	}

	@Test
	void theStandardSetFailsTheCheckForARedGreenDeficiency(){
		final List<ColorChecks.Problem> problems = ColorChecks.check(CustomColors.from(ColorTheme.STANDARD),
			Set.of(ColorVisionDeficiency.DEUTERANOPIA));

		Assertions.assertTrue(problems.stream().anyMatch(problem -> problem.kind() == ColorChecks.Kind.TOO_CLOSE
			&& problem.group() == ColorChecks.Group.STATES && problem.deficiency() == ColorVisionDeficiency.DEUTERANOPIA
			&& "OK".equals(problem.first()) && "ERROR".equals(problem.second())));
		//with normal vision only, nothing is said about the deficiency
		Assertions.assertTrue(ColorChecks.check(CustomColors.from(ColorTheme.STANDARD), Set.of()).stream()
			.noneMatch(problem -> problem.deficiency() != null));
	}

	@Test
	void twoEqualColoursAndAnUnreadableTextAreFound(){
		final CustomColors colors = CustomColors.from(ColorTheme.RED_GREEN);
		colors.setCategorical(5, colors.categorical(2));
		colors.set(ColorRole.WARNING, false, 0xFFFF99);

		final List<ColorChecks.Problem> problems = ColorChecks.check(colors, Set.of());

		Assertions.assertTrue(problems.stream().anyMatch(problem -> problem.kind() == ColorChecks.Kind.TOO_CLOSE
			&& problem.group() == ColorChecks.Group.ROLES && "ROLE_3".equals(problem.first()) && "ROLE_6".equals(problem.second())));
		Assertions.assertTrue(problems.stream().anyMatch(problem -> problem.kind() == ColorChecks.Kind.UNREADABLE
			&& "WARNING".equals(problem.first()) && !problem.dark()));
	}

}
