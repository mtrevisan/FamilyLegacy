package io.github.mtrevisan.calendars;

import io.github.mtrevisan.calendars.astronomy.FallbackEphemerisEngine;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


class FallbackEphemerisEngineTest{

	@Test
	void theMessageSaysThatThePluginIsNotInstalledWhenThereIsNoFailure(){
		final FallbackEphemerisEngine engine = new FallbackEphemerisEngine();

		final UnsupportedOperationException exception = Assertions.assertThrows(UnsupportedOperationException.class,
			() -> engine.findNextNewMoon(2_451_545.));

		Assertions.assertTrue(exception.getMessage().contains("not installed"));
	}

	@Test
	void theMessageCarriesTheCauseWhenThePluginCouldNotBeLoaded(){
		final FallbackEphemerisEngine engine = new FallbackEphemerisEngine("module clash");

		final UnsupportedOperationException exception = Assertions.assertThrows(UnsupportedOperationException.class,
			() -> engine.calculateApparentSunLongitude(2_451_545.));

		Assertions.assertTrue(exception.getMessage().contains("module clash"));
		Assertions.assertFalse(exception.getMessage().contains("not installed"));
		Assertions.assertFalse(engine.isAvailable());
		Assertions.assertTrue(engine.isLoadFailure());
		Assertions.assertFalse(new FallbackEphemerisEngine().isLoadFailure());
	}

}
