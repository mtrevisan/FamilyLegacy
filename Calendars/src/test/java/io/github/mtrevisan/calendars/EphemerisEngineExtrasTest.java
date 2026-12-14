package io.github.mtrevisan.calendars;

import io.github.mtrevisan.calendars.assistant.CalendarConversionTool;
import io.github.mtrevisan.calendars.assistant.DateSuggestion;
import io.github.mtrevisan.calendars.astronomy.EphemerisEngine;
import io.github.mtrevisan.calendars.astronomy.EphemerisEngineFactory;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;


class EphemerisEngineExtrasTest{

	private static final double J2000 = 2_451_545.;


	@Test
	void nutationInLongitudeAtJ2000(){
		final EphemerisEngine engine = EphemerisEngineFactory.getEngine();
		Assertions.assertTrue(engine.isAvailable());

		//about -13.9″ on 1 January 2000
		final double arcseconds = Math.toDegrees(engine.calculateNutationInLongitude(J2000)) * 3600.;
		Assertions.assertEquals(-13.9, arcseconds, 0.3);
	}

	@Test
	void deltaTAndItsUncertainty(){
		final EphemerisEngine engine = EphemerisEngineFactory.getEngine();

		Assertions.assertEquals(64., engine.deltaTSeconds(J2000), 1.);
		final double now = engine.deltaTUncertaintySeconds(J2000);
		final double medieval = engine.deltaTUncertaintySeconds(J2000 - 500. * 365.25);
		Assertions.assertTrue(medieval > 10. * now, now + " " + medieval);
	}

	@Test
	void aChineseDateBeforeTheShixianReformSaysThatItIsAnExtrapolation(){
		final String key = "date_assistant.assumption.chinese_pre_shixian";

		Assertions.assertTrue(mentions(CalendarConversionTool.convert("chinese", "1600年 正月 初一"), key));
		Assertions.assertFalse(mentions(CalendarConversionTool.convert("chinese", "1700年 正月 初一"), key));
	}

	private static boolean mentions(final List<DateSuggestion> suggestions, final String key){
		return suggestions.stream()
			.anyMatch(suggestion -> suggestion.assumptions().stream()
				.anyMatch(assumption -> key.equals(assumption.key())));
	}

}
