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
package io.github.mtrevisan.familylegacy;

import io.github.mtrevisan.familylegacy.colors.ColorPalette;
import io.github.mtrevisan.familylegacy.colors.ColorTheme;
import io.github.mtrevisan.familylegacy.preferences.MediaPathDisplay;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.File;


/** What a test changes in the static state is not seen by the next one (the first test changes it, the second looks). */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@ExtendWith(StaticStateExtension.class)
class StaticStateExtensionTest{

	@Test
	@Order(1)
	void aTestChangesTheStaticState(){
		ColorPalette.use(ColorTheme.values()[ColorTheme.values().length - 1]);
		MediaPathDisplay.setDocumentFile(new File("somewhere/file.flef"));

		Assertions.assertNotNull(MediaPathDisplay.baseDirectory(null));
	}

	@Test
	@Order(2)
	void theNextOneStartsFromAFreshStart(){
		Assertions.assertEquals(ColorTheme.STANDARD, ColorPalette.current());
		Assertions.assertNull(MediaPathDisplay.baseDirectory(null));
	}

}
