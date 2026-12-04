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
package io.github.mtrevisan.familylegacy.ui.components.projections.chronomap;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;


/** How the markers of the map are merged into bubbles. */
class MarkerClusteringTest{

	@Test
	void pointsInTheSameCellFormOneGroup(){
		final List<List<Integer>> groups = ChronomapOverlayPainter.cluster(new int[]{10, 12, 200}, new int[]{10, 11, 200}, 28);

		Assertions.assertEquals(List.of(List.of(0, 1), List.of(2)), groups);
	}

	@Test
	void negativeCoordinatesDoNotCollideWithPositiveOnes(){
		final List<List<Integer>> groups = ChronomapOverlayPainter.cluster(new int[]{-5, 5}, new int[]{5, 5}, 28);

		Assertions.assertEquals(2, groups.size());
	}

	@Test
	void everyPointBelongsToExactlyOneGroup(){
		final int n = 500;
		final int[] xs = new int[n];
		final int[] ys = new int[n];
		for(int i = 0; i < n; i ++){
			xs[i] = (i * 37) % 900 - 100;
			ys[i] = (i * 91) % 700 - 50;
		}

		int total = 0;
		for(final List<Integer> group : ChronomapOverlayPainter.cluster(xs, ys, 28))
			total += group.size();

		Assertions.assertEquals(n, total);
	}

	@Test
	void theBubbleGrowsSlowlyWithTheCount(){
		Assertions.assertTrue(ChronomapOverlayPainter.bubbleRadius(2) < ChronomapOverlayPainter.bubbleRadius(100));
		Assertions.assertTrue(ChronomapOverlayPainter.bubbleRadius(100000) < 30);
	}
}
