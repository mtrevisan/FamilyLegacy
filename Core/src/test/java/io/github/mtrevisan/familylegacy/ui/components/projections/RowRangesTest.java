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

import io.github.mtrevisan.familylegacy.ui.components.projections.common.RowRanges;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


/** The rows a paint looks at are exactly those that touch the clip. */
class RowRangesTest{

	private static final int TOP = 20;
	private static final int ROW = 18;


	@Test
	void uniformRowsMatchTheBruteForceScan(){
		final int count = 40;
		for(int clipY = -30; clipY < TOP + count * ROW + 30; clipY += 7)
			for(int clipHeight = 1; clipHeight < 120; clipHeight += 5){
				int expectedFirst = -1;
				int expectedLast = -1;
				for(int i = 0; i < count; i ++){
					final int rowTop = TOP + i * ROW;
					if(rowTop < clipY + clipHeight && rowTop + ROW > clipY){
						if(expectedFirst < 0)
							expectedFirst = i;
						expectedLast = i;
					}
				}
				final int first = RowRanges.firstRow(clipY, TOP, ROW);
				final int last = RowRanges.lastRow(clipY, clipHeight, TOP, ROW, count);
				if(expectedFirst < 0)
					Assertions.assertTrue(first > last, "clip " + clipY + "+" + clipHeight);
				else{
					Assertions.assertEquals(expectedFirst, first, "clip " + clipY + "+" + clipHeight);
					Assertions.assertEquals(expectedLast, last, "clip " + clipY + "+" + clipHeight);
				}
			}
	}

	@Test
	void lowerBoundFindsTheFirstKeyReachingTheValue(){
		final int[] keys = {3, 5, 5, 9, 12};
		Assertions.assertEquals(0, RowRanges.lowerBound(keys.length, i -> keys[i], 0));
		Assertions.assertEquals(1, RowRanges.lowerBound(keys.length, i -> keys[i], 4));
		Assertions.assertEquals(1, RowRanges.lowerBound(keys.length, i -> keys[i], 5));
		Assertions.assertEquals(3, RowRanges.lowerBound(keys.length, i -> keys[i], 6));
		Assertions.assertEquals(5, RowRanges.lowerBound(keys.length, i -> keys[i], 13));
		Assertions.assertEquals(0, RowRanges.lowerBound(0, i -> 0, 1));
	}

}
