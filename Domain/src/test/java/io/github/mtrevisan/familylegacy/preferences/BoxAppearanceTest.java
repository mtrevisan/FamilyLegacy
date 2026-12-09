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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


/** What a box shows, for each content: the compact one has the name only, the detailed one everything, the standard one what is ticked. */
class BoxAppearanceTest{

	@Test
	void theDefaultIsTheNameAndTheYearsWithThePhoto(){
		final BoxAppearance appearance = BoxAppearance.DEFAULT;

		Assertions.assertEquals(BoxAppearance.Density.STANDARD, appearance.density());
		Assertions.assertTrue(appearance.photo());
		Assertions.assertTrue(appearance.showDates());
		Assertions.assertFalse(appearance.showOccupation());
		Assertions.assertTrue(appearance.showAge());
	}

	@Test
	void theCompactContentHasTheNameOnlyWhateverIsTicked(){
		final BoxAppearance appearance = new BoxAppearance(BoxAppearance.Density.COMPACT, true, true, true);

		Assertions.assertFalse(appearance.showDates());
		Assertions.assertFalse(appearance.showOccupation());
		Assertions.assertFalse(appearance.showAge());
	}

	@Test
	void theStandardContentHasWhatIsTicked(){
		final BoxAppearance appearance = new BoxAppearance(BoxAppearance.Density.STANDARD, true, true, false);

		Assertions.assertTrue(appearance.showDates());
		Assertions.assertTrue(appearance.showOccupation());
		Assertions.assertFalse(appearance.showAge());
	}

	@Test
	void theDetailedContentHasEverythingWhateverIsTicked(){
		final BoxAppearance appearance = new BoxAppearance(BoxAppearance.Density.DETAILED, false, false, false);

		Assertions.assertTrue(appearance.showDates());
		Assertions.assertTrue(appearance.showOccupation());
		Assertions.assertTrue(appearance.showAge());
		//the photo is a choice of its own
		Assertions.assertFalse(appearance.photo());
	}

	@Test
	void theIdentifierAndTheSexFollowTheContentLikeTheOthers(){
		final BoxAppearance standard = new BoxAppearance(BoxAppearance.Density.STANDARD, true, false, true, true, false);

		Assertions.assertTrue(standard.showId());
		Assertions.assertFalse(standard.showSex());
		Assertions.assertTrue(new BoxAppearance(BoxAppearance.Density.DETAILED, true, false, false, false, false).showSex());
		Assertions.assertFalse(new BoxAppearance(BoxAppearance.Density.COMPACT, true, true, true, true, true).showId());
	}

}
