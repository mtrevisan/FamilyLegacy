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
package io.github.mtrevisan.familylegacy.ui.components.projections.dossier;

import io.github.mtrevisan.familylegacy.ui.helpers.ThemedColor;
import io.github.mtrevisan.familylegacy.ui.helpers.UiFonts;

import java.awt.Color;
import java.awt.Font;


/** The colors, the fonts and the measures shared by the dossier panels (individual and group). */
final class DossierStyle{

	static final Color HEADER_BACKGROUND = ThemedColor.of(240, 236, 228);
	static final Color HEADER_BACKGROUND_HOVER = ThemedColor.of(232, 226, 214);
	static final Color HEADER_BORDER = ThemedColor.of(210, 205, 195);
	static final Color HEADER_TEXT = ThemedColor.of(40, 35, 25);
	static final Color SECTION_BACKGROUND = ThemedColor.of(250, 249, 245);
	static final Color ROW_BACKGROUND_ALT = ThemedColor.of(246, 244, 238);
	static final Color ROW_BACKGROUND_HOVER = ThemedColor.of(238, 232, 218);
	static final Color LABEL_COLOR = ThemedColor.of(60, 55, 45);
	static final Color VALUE_COLOR = ThemedColor.of(30, 30, 30);
	static final Color SUBTITLE_COLOR = ThemedColor.of(120, 115, 100);
	static final Color EVIDENCE_COLOR = ThemedColor.of(90, 120, 90);
	static final Color LINK_COLOR = ThemedColor.of(30, 80, 180);
	static final Color EMPTY_COLOR = ThemedColor.of(140, 130, 120);

	static final Font HEADER_FONT = UiFonts.of(Font.BOLD, 12);
	static final Font LABEL_FONT = UiFonts.of(Font.BOLD, 11);
	static final Font VALUE_FONT = UiFonts.of(Font.PLAIN, 12);
	static final Font SUBTITLE_FONT = UiFonts.of(Font.ITALIC, 10);
	static final Font EVIDENCE_FONT = UiFonts.of(Font.PLAIN, 9);
	static final Font TITLE_FONT = UiFonts.of(Font.BOLD, 14);
	static final Font EMPTY_FONT = UiFonts.of(Font.ITALIC, 12);

	static final int LABEL_WIDTH = 110;


	private DossierStyle(){}

}
