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
package io.github.mtrevisan.familylegacy.ui.components.markdown;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import javax.swing.JPopupMenu;
import java.util.ArrayList;
import java.util.List;


class TableSizePickerTest{

	private static TableSizePicker picker(final List<int[]> chosen){
		return new TableSizePicker(new JPopupMenu(), (rows, columns) -> chosen.add(new int[]{rows, columns}));
	}


	@Test
	void theMouseMarksTheCellsUpToThePointer(){
		final TableSizePicker picker = picker(new ArrayList<>());
		//(the cells are 18 pixels with a gap of 3, from 8 pixels of margin: the third one starts at 8 + 2 * 21)
		picker.mark(8 + 2 * 21 + 5, 8 + 4 * 21 + 5);
		Assertions.assertEquals(5, picker.getRows());
		Assertions.assertEquals(3, picker.getColumns());
	}

	@Test
	void aPointerOutsideTheGridIsTheNearestCell(){
		final TableSizePicker picker = picker(new ArrayList<>());
		picker.mark(-50, -50);
		Assertions.assertEquals(1, picker.getRows());
		Assertions.assertEquals(1, picker.getColumns());

		picker.mark(5000, 5000);
		Assertions.assertEquals(TableSizePicker.MAX_ROWS, picker.getRows());
		Assertions.assertEquals(TableSizePicker.MAX_COLUMNS, picker.getColumns());
	}

	@Test
	void theArrowsChangeTheSizeWithinTheGrid(){
		final TableSizePicker picker = picker(new ArrayList<>());
		Assertions.assertEquals(3, picker.getRows());
		Assertions.assertEquals(3, picker.getColumns());

		picker.step(1, 2);
		Assertions.assertEquals(4, picker.getRows());
		Assertions.assertEquals(5, picker.getColumns());

		for(int i = 0; i < 20; i ++)
			picker.step(-1, -1);
		Assertions.assertEquals(1, picker.getRows());
		Assertions.assertEquals(1, picker.getColumns());
	}

	@Test
	void choosingGivesTheSize(){
		final List<int[]> chosen = new ArrayList<>();
		final TableSizePicker picker = picker(chosen);
		picker.step(1, 0);
		picker.choose();

		Assertions.assertEquals(1, chosen.size());
		Assertions.assertArrayEquals(new int[]{4, 3}, chosen.getFirst());
	}

}
