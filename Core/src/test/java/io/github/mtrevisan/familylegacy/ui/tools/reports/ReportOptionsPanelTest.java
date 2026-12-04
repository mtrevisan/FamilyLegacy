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
package io.github.mtrevisan.familylegacy.ui.tools.reports;

import io.github.mtrevisan.familylegacy.privacy.LivingPrivacy;
import io.github.mtrevisan.familylegacy.reports.ReportConfig;
import io.github.mtrevisan.familylegacy.reports.ReportOption;
import io.github.mtrevisan.familylegacy.reports.i18n.ReportLanguage;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


/**
 * Each widget of the options panel must reach the option it stands for: every option is changed in turn, so a widget tied to the wrong
 * option, or to none, makes the configuration read back differ.
 */
class ReportOptionsPanelTest{

	/** @return	The configuration with every option changed to a value that is not the one of the defaults. */
	private static ReportConfig everyOptionChanged(final ReportConfig defaults){
		ReportConfig config = defaults.withLivingPrivacy(LivingPrivacy.HIDE);
		for(final ReportOption option : ReportOption.values())
			config = config.with(option, another(option.valueIn(defaults)));
		return config;
	}

	private static Object another(final Object value){
		return switch(value){
			case Boolean flag -> !flag;
			case Integer number -> number + 3;
			case String text -> "n/a";
			case Enum<?> constant -> {
				final Object[] constants = constant.getDeclaringClass().getEnumConstants();
				yield constants[(constant.ordinal() + 1) % constants.length];
			}
			default -> throw new IllegalStateException("Unknown kind of option " + value);
		};
	}


	@Test
	void theDefaultsSurviveTheRoundTripThroughThePanel(){
		final ReportConfig defaults = ReportConfig.defaults();

		final ReportConfig read = new ReportOptionsPanel(defaults).toConfig(ReportLanguage.ENGLISH);

		Assertions.assertEquals(defaults, read);
	}

	@Test
	void everyOptionReachesItsOwnWidget(){
		final ReportConfig flipped = everyOptionChanged(ReportConfig.defaults());

		final ReportConfig read = new ReportOptionsPanel(flipped).toConfig(ReportLanguage.ENGLISH);

		Assertions.assertEquals(flipped, read);
	}

	@Test
	void theChronologicalTimelineIsOffAndThePicturesAreOnByDefault(){
		final ReportConfig defaults = ReportConfig.defaults();

		Assertions.assertFalse(defaults.timeline());
		Assertions.assertTrue(defaults.includePictures());
		Assertions.assertTrue(defaults.indexIndividuals());
		Assertions.assertTrue(defaults.indexPlaces());
	}

}
