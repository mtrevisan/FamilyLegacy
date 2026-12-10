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

import io.github.mtrevisan.familylegacy.privacy.PrivacyLevel;
import io.github.mtrevisan.familylegacy.privacy.PrivacyResolver;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;


/** The level of privacy is told by a shape and not only by a colour. */
class PrivacyBadgeTest{

	private static PrivacyResolver.Effective effective(final PrivacyLevel level, final PrivacyResolver.Origin origin){
		return new PrivacyResolver.Effective(level, origin, null, null);
	}

	/** @return	The pixels that are painted at all, ignoring which colour they are. */
	private static boolean[] shape(final BufferedImage image){
		final boolean[] mask = new boolean[image.getWidth() * image.getHeight()];
		for(int y = 0; y < image.getHeight(); y ++)
			for(int x = 0; x < image.getWidth(); x ++)
				mask[y * image.getWidth() + x] = (image.getRGB(x, y) >>> 24) > 40 && (image.getRGB(x, y) & 0xFFFFFF) != 0xFFFFFF;
		return mask;
	}

	private static BufferedImage padlock(final PrivacyLevel level, final PrivacyResolver.Origin origin){
		final BufferedImage image = new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = image.createGraphics();
		g.setColor(Color.WHITE);
		g.fillRect(0, 0, 20, 20);
		PrivacyBadge.of(effective(level, origin)).paintIcon(null, g, 4, 3);
		g.dispose();
		return image;
	}

	private static BufferedImage ring(final PrivacyLevel level){
		final BufferedImage image = new BufferedImage(40, 40, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = image.createGraphics();
		g.setColor(Color.WHITE);
		g.fillRect(0, 0, 40, 40);
		PrivacyBadge.paintRing(g, effective(level, PrivacyResolver.Origin.DECLARED), 20, 20, 6);
		g.dispose();
		return image;
	}


	@Test
	void aConfidentialPadlockHasAKeyholeAndARestrictedOneHasNot(){
		for(final PrivacyResolver.Origin origin : new PrivacyResolver.Origin[]{PrivacyResolver.Origin.DECLARED, PrivacyResolver.Origin.INHERITED})
			Assertions.assertFalse(java.util.Arrays.equals(shape(padlock(PrivacyLevel.RESTRICTED, origin)),
				shape(padlock(PrivacyLevel.CONFIDENTIAL, origin))), origin.name());
	}

	@Test
	void aConfidentialRingIsDoubled(){
		Assertions.assertFalse(java.util.Arrays.equals(shape(ring(PrivacyLevel.RESTRICTED)), shape(ring(PrivacyLevel.CONFIDENTIAL))));
	}

}
