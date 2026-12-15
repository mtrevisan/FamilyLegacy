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
package io.github.mtrevisan.familylegacy.ui.components.projections.common;

import java.util.function.IntUnaryOperator;


/**
 * Which rows of a vertical stack of rows a paint (or a hit test) has to look at, so that a long list is not scanned from the first
 * row at every repaint.
 */
public final class RowRanges{

	private RowRanges(){}


	/**
	 * The first row of a stack of rows of the same height that touches the vertical range {@code [clipY, clipY + clipHeight)}.
	 * Row {@code i} occupies {@code [top + i * rowHeight, top + (i + 1) * rowHeight)}.
	 *
	 * @param clipY	The top of the range.
	 * @param top	The y of the first row.
	 * @param rowHeight	The height of a row (greater than zero).
	 * @return	The index of the row, never negative (it may be past the last row).
	 */
	public static int firstRow(final int clipY, final int top, final int rowHeight){
		return Math.max(0, Math.floorDiv(clipY - top, rowHeight));
	}

	/**
	 * The last row of a stack of rows of the same height that touches the vertical range {@code [clipY, clipY + clipHeight)}.
	 *
	 * @param clipY	The top of the range.
	 * @param clipHeight	The height of the range.
	 * @param top	The y of the first row.
	 * @param rowHeight	The height of a row (greater than zero).
	 * @param rowCount	The number of rows.
	 * @return	The index of the row (inclusive); {@code -1} if there is none, so that {@code firstRow(...) <= lastRow(...)} is false.
	 */
	public static int lastRow(final int clipY, final int clipHeight, final int top, final int rowHeight, final int rowCount){
		if(clipHeight <= 0)
			return -1;

		return Math.min(rowCount - 1, Math.floorDiv(clipY + clipHeight - 1 - top, rowHeight));
	}

	/**
	 * Binary search for the first index whose key is not less than the value.
	 *
	 * @param size	The number of items.
	 * @param keyOf	The key of the item at an index; it must not decrease with the index.
	 * @param value	The value to reach.
	 * @return	The index of the first item with {@code keyOf(index) >= value}, {@code size} if there is none.
	 */
	public static int lowerBound(final int size, final IntUnaryOperator keyOf, final int value){
		int low = 0;
		int high = size;
		while(low < high){
			final int middle = (low + high) >>> 1;
			if(keyOf.applyAsInt(middle) < value)
				low = middle + 1;
			else
				high = middle;
		}
		return low;
	}

}
