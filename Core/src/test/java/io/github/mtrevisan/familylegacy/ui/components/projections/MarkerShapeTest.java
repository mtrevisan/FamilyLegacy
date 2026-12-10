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
package io.github.mtrevisan.familylegacy.ui.components.projections;

import io.github.mtrevisan.familylegacy.ui.components.projections.chronomap.ChronomapOverlayPainter;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.awt.Shape;
import java.awt.geom.Area;
import java.util.HashSet;
import java.util.Set;


/** The marker of an owner on the maps has a shape that goes with its colour, so the colour is not the only sign. */
class MarkerShapeTest{

	@Test
	void theShapesAreFourAndDifferent(){
		final Set<Double> areas = new HashSet<>();
		for(int variant = 0; variant < ChronomapOverlayPainter.SHAPES; variant ++){
			final Shape shape = ChronomapOverlayPainter.markerShape(variant, 20, 20, 6);
			final Area area = new Area(shape);
			Assertions.assertFalse(area.isEmpty());
			Assertions.assertTrue(area.getBounds2D().getWidth() <= 16 && area.getBounds2D().getHeight() <= 16);
			areas.add(Math.round(approximateArea(shape) * 10.) / 10.);
		}
		Assertions.assertEquals(ChronomapOverlayPainter.SHAPES, areas.size());
	}

	@Test
	void theSameOwnerHasAlwaysTheSameShapeAndManyShapesAreUsed(){
		final Set<Integer> used = new HashSet<>();
		for(int i = 0; i < 200; i ++){
			final String id = "I" + i;
			Assertions.assertEquals(ChronomapOverlayPainter.shapeOf(id), ChronomapOverlayPainter.shapeOf(id));
			used.add(ChronomapOverlayPainter.shapeOf(id));
		}
		Assertions.assertEquals(ChronomapOverlayPainter.SHAPES, used.size());
	}

	/** The area by sampling: enough to tell the four shapes apart. */
	private static double approximateArea(final Shape shape){
		int inside = 0;
		for(int x = 0; x < 400; x ++)
			for(int y = 0; y < 400; y ++)
				if(shape.contains(x / 10., y / 10.))
					inside ++;
		return inside / 100.;
	}

}
