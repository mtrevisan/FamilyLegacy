package io.github.mtrevisan.ephemeris.helpers;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


class MathAndJulianDateFixesTest{

	@Test
	void negativeDegreesNegateTheWholeAngle(){
		Assertions.assertEquals(5.5, MathHelper.toDegrees(5, 30, 0.), 1.e-12);
		Assertions.assertEquals(-5.5, MathHelper.toDegrees(-5, 30, 0.), 1.e-12);
		Assertions.assertEquals(-5. - 1. / 60. - 30. / 3600., MathHelper.toDegrees(-5, 1, 30.), 1.e-12);
	}

	@Test
	void julianDateOfNotFiniteNumberIsRejected(){
		Assertions.assertThrows(IllegalArgumentException.class, () -> JulianDate.dateTimeOf(Double.NaN));
		Assertions.assertThrows(IllegalArgumentException.class, () -> JulianDate.dateTimeOf(Double.POSITIVE_INFINITY));
	}

	@Test
	void julianDateOfNegativeYearsAndTheStartOfTheEra(){
		//JD 0 is noon of 1 January 4713 BC (the year -4712), so its midnight is -0.5
		Assertions.assertEquals(-0.5, JulianDate.ofHistorical(-4712, 1, 1), 1.e-9);
		Assertions.assertEquals(59.5, JulianDate.ofHistorical(-4712, 3, 1), 1.e-9);
		Assertions.assertEquals(1721117.5, JulianDate.ofHistorical(0, 3, 1), 1.e-9);
		Assertions.assertEquals(1721423.5, JulianDate.ofHistorical(1, 1, 1), 1.e-9);
	}

	@Test
	void januaryAndFebruaryOfJulianYears(){
		Assertions.assertEquals(2268932.5, JulianDate.ofHistorical(1500, 1, 1), 1.e-9);
		//1500 is a leap year in the Julian calendar
		Assertions.assertEquals(2268991.5, JulianDate.ofHistorical(1500, 2, 29), 1.e-9);
		Assertions.assertEquals(2086338.5, JulianDate.ofHistorical(1000, 2, 1), 1.e-9);
	}

	@Test
	void julianCalendarContiguityAroundTheReform(){
		Assertions.assertEquals(1., JulianDate.ofHistorical(1582, 10, 15) - JulianDate.ofHistorical(1582, 10, 4), 1.e-9);
	}

}
