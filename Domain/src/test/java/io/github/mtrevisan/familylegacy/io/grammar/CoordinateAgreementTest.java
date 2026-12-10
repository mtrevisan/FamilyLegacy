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
package io.github.mtrevisan.familylegacy.io.grammar;

import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.ScalarChecks;
import io.github.mtrevisan.familylegacy.io.model.readers.GeoCoordinate;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;


/**
 * {@code ScalarChecks} has its own coordinate pattern (using {@code GeoCoordinate} would make a package cycle): this test keeps the two
 * in agreement.
 */
class CoordinateAgreementTest{

	private static final List<String> WRITTEN = List.of(
		//ISO 6709, the form written in the places
		"+45.4386+012.3352/", "+45.650556+12.213333/", "-33.8600+151.2000/", "+00.0000+000.0000/", "-90.0+180.0/",
		//hemispheres
		"N45.650556 E12.213333", "45.650556N 12.213333E", "N45.650556E12.213333", "45.650556 N 12.213333 E", "S33.86 W70.65",
		//plain decimals
		"45.650556, 12.213333", "-33.86, 151.20", "45 12", "45.65° 12.21°");
	private static final List<String> BAD = List.of(
		"+91.0+012.0/", "+45.0+181.0/", "abc", "N45 X12", "95.0, 12.0", "45.0, 190.0", "1.2.3, 4.5");


	@Test
	void everyFormThatGeoCoordinateParsesIsAccepted(){
		for(final String text : WRITTEN){
			Assertions.assertNotNull(GeoCoordinate.parse(text), text);
			Assertions.assertNull(ScalarChecks.problem(ScalarChecks.TYPE_COORD, text), text);
		}
	}

	@Test
	void clearlyBadCoordinatesAreRejectedByBoth(){
		for(final String text : BAD){
			Assertions.assertNull(GeoCoordinate.parse(text), text);
			Assertions.assertNotNull(ScalarChecks.problem(ScalarChecks.TYPE_COORD, text), text);
		}
	}

	@Test
	void theTwoAgreeOnAGridOfPoints(){
		for(int lat = -95; lat <= 95; lat += 5)
			for(int lon = -185; lon <= 185; lon += 5){
				final String text = String.format(Locale.ROOT, "%+.4f, %+.4f", lat + 0.25, lon + 0.5);
				Assertions.assertEquals(GeoCoordinate.parse(text) != null, ScalarChecks.problem(ScalarChecks.TYPE_COORD, text) == null, text);
			}
	}

}
