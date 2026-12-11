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
package io.github.mtrevisan.familylegacy.ui.components.lists;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


/** The waveform keeps the peaks, never more than the storage whatever the length of the audio. */
class TimeRangeDialogPeaksTest{

	@Test
	void shortAudioKeepsEverySample(){
		final TimeRangeDialog.PeakReducer reducer = new TimeRangeDialog.PeakReducer();
		reducer.add(3);
		reducer.add(10);
		reducer.add(7);

		Assertions.assertArrayEquals(new int[]{3, 10, 7}, reducer.peaks());
	}

	@Test
	void longAudioIsReducedKeepingTheMaximum(){
		final TimeRangeDialog.PeakReducer reducer = new TimeRangeDialog.PeakReducer();
		final int samples = 5 * TimeRangeDialog.PeakReducer.MAX_PEAKS + 17;
		for(int i = 0; i < samples; i ++)
			reducer.add(i == 12_345? 32_000: 100);

		final int[] peaks = reducer.peaks();

		Assertions.assertTrue(peaks.length <= TimeRangeDialog.PeakReducer.MAX_PEAKS);
		Assertions.assertTrue(peaks.length > TimeRangeDialog.PeakReducer.MAX_PEAKS / 2 - 1);
		int max = 0;
		for(final int peak : peaks)
			max = Math.max(max, peak);
		Assertions.assertEquals(32_000, max);
	}

}
