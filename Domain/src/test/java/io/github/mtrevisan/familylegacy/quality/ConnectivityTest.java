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
package io.github.mtrevisan.familylegacy.quality;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;


/** The trees of the file, the steps between two individuals, and the descent. */
class ConnectivityTest{

	private static DuplicateFinderService.Profile profile(final String id, final Set<String> parents, final Set<String> children,
			final Set<String> spouses){
		return new DuplicateFinderService.Profile(id, id, null, Set.of(), Set.of(), Set.of(), null, null, parents, children, Set.of(),
			spouses, Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), Map.of(), Set.of());
	}

	/** grandfather G -> father F -> son S; M is the spouse of F; X and Y are unrelated (X alone, Y alone). */
	private static Map<String, DuplicateFinderService.Profile> family(){
		final Map<String, DuplicateFinderService.Profile> profiles = new LinkedHashMap<>();
		profiles.put("G", profile("G", Set.of(), Set.of("F"), Set.of()));
		profiles.put("F", profile("F", Set.of("G"), Set.of("S"), Set.of("M")));
		profiles.put("M", profile("M", Set.of(), Set.of("S"), Set.of("F")));
		profiles.put("S", profile("S", Set.of("F", "M"), Set.of(), Set.of()));
		profiles.put("X", profile("X", Set.of(), Set.of(), Set.of()));
		profiles.put("Y", profile("Y", Set.of(), Set.of("Z"), Set.of()));
		profiles.put("Z", profile("Z", Set.of("Y"), Set.of(), Set.of()));
		return profiles;
	}


	@Test
	void trees(){
		final Connectivity connectivity = Connectivity.of(family());

		Assertions.assertTrue(connectivity.inSameTree("G", "S"));
		Assertions.assertFalse(connectivity.inDifferentTrees("G", "S"));
		Assertions.assertTrue(connectivity.inDifferentTrees("G", "Y"));
		//an individual with no relative is in no tree
		Assertions.assertFalse(connectivity.inSameTree("X", "G"));
		Assertions.assertFalse(connectivity.inDifferentTrees("X", "G"));
	}

	@Test
	void distance(){
		final Map<String, DuplicateFinderService.Profile> profiles = family();
		final Connectivity connectivity = Connectivity.of(profiles);

		Assertions.assertEquals(1, connectivity.distance(profiles, "F", "S", 3));
		Assertions.assertEquals(2, connectivity.distance(profiles, "G", "S", 3));
		Assertions.assertEquals(2, connectivity.distance(profiles, "G", "M", 3));
		//too far
		Assertions.assertEquals(0, connectivity.distance(profiles, "G", "S", 1));
		//not connected
		Assertions.assertEquals(0, connectivity.distance(profiles, "G", "Z", 10));
	}

	@Test
	void descends(){
		final Map<String, DuplicateFinderService.Profile> profiles = family();
		final Connectivity connectivity = Connectivity.of(profiles);

		Assertions.assertTrue(connectivity.descends(profiles, profiles.get("S"), "G"));
		Assertions.assertTrue(connectivity.descends(profiles, profiles.get("S"), "F"));
		Assertions.assertFalse(connectivity.descends(profiles, profiles.get("G"), "S"));
		//a spouse is not an ancestor
		Assertions.assertFalse(connectivity.descends(profiles, profiles.get("F"), "M"));
	}

}
