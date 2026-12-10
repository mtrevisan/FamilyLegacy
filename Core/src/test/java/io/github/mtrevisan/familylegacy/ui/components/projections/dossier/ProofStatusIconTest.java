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

import io.github.mtrevisan.familylegacy.dossier.ProofStatus;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;


/** The proof status is told by a shape with a sign in it, not only by a colour. */
class ProofStatusIconTest{

	/** @return	The picture of the icon in grey levels only, so that the colour does not count. */
	private static int[] grey(final ProofStatus status){
		final BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
		final Graphics2D g = image.createGraphics();
		g.setColor(Color.WHITE);
		g.fillRect(0, 0, 16, 16);
		new ProofStatusIcon(status).paintIcon(null, g, 2, 2);
		g.dispose();
		final int[] levels = new int[16 * 16];
		for(int i = 0; i < levels.length; i ++){
			final int rgb = image.getRGB(i % 16, i / 16);
			//only "white or not": the glyph is white inside the shape
			levels[i] = (rgb & 0xFFFFFF) == 0xFFFFFF? 0: 1;
		}
		return levels;
	}

	@Test
	void everyStatusHasItsOwnShape(){
		final ProofStatus[] all = ProofStatus.values();
		for(int i = 0; i < all.length; i ++)
			for(int j = i + 1; j < all.length; j ++)
				Assertions.assertFalse(Arrays.equals(grey(all[i]), grey(all[j])), all[i] + " looks like " + all[j]);
	}

}
