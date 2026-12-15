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
package io.github.mtrevisan.familylegacy.state;

import io.github.mtrevisan.familylegacy.colors.ColorPalette;
import io.github.mtrevisan.familylegacy.colors.ColorTheme;
import io.github.mtrevisan.familylegacy.colors.CustomColors;
import io.github.mtrevisan.familylegacy.events.EventSummary;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.preferences.MediaPathDisplay;
import io.github.mtrevisan.familylegacy.research.ResearchSummary;


/**
 * The state that the application keeps in static fields (the colours in use, the folder of the open file, the caches of the
 * summaries), and the one way to bring it back to what a fresh start has. A test that uses any of it must not leave it changed for the
 * next one: the tests call {@link #reset()} before and after each test (see the {@code StaticStateExtension} of each module).
 * <p>
 * What is saved in the user preferences ({@code BoxAppearance}, {@code OrderPreferences}) is not here: it is not a state of the process
 * but a setting of the user, and putting it back would write the preferences.
 * </p>
 */
public final class StaticState{

	private StaticState(){}


	/** Puts the static state back to what a fresh start has. */
	public static void reset(){
		ColorPalette.use(ColorTheme.STANDARD);
		CustomColors.use(CustomColors.from(ColorTheme.STANDARD));
		MediaPathDisplay.setDocumentFile(null);
		FLEFRecord.onMultipleChildren(FLEFRecord.defaultMultipleChildrenReporter());
		EventSummary.invalidate();
		ResearchSummary.invalidate();
	}

}
