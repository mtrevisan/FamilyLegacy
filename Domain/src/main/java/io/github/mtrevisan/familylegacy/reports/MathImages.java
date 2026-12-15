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
package io.github.mtrevisan.familylegacy.reports;

import io.github.mtrevisan.familylegacy.util.TempDirectory;
import io.github.mtrevisan.reports.ReportSection;
import org.apache.commons.lang3.StringUtils;
import org.scilab.forge.jlatexmath.TeXConstants;
import org.scilab.forge.jlatexmath.TeXFormula;
import org.scilab.forge.jlatexmath.TeXIcon;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;


/**
 * The typeset image of a formula (LaTeX, as written between {@code $$} in a story). The image is a PNG in a temporary directory, so that every
 * format of the reports shows it as it shows any image; a formula that cannot be typeset gives no image and is left as code.
 */
final class MathImages{

	/** The size of the font of the formula, in pixels (the image is not scaled by the formats: a pixel is about a point). */
	private static final float FONT_SIZE = 20.f;
	private static final int PADDING = 4;

	/** The formulas already typeset; the value is {@link #FAILED} for a formula that cannot be typeset, so it is not tried again. */
	private static final int CACHE_SIZE = 512;
	/** (the least recently used formula is forgotten when there are more than {@link #CACHE_SIZE}: its image stays in the temp folder until exit) */
	private static final Map<String, Path> CACHE = new LinkedHashMap<>(16, 0.75f, true){
		@Override
		protected boolean removeEldestEntry(final Map.Entry<String, Path> eldest){
			return (size() > CACHE_SIZE);
		}
	};
	private static final Path FAILED = Path.of(StringUtils.EMPTY);
	private static Path directory;
	private static int counter;


	private MathImages(){}


	/**
	 * @param latex	The formula.
	 * @return	The image of the formula, with the formula as its source; {@code null} if the formula cannot be typeset.
	 */
	static synchronized ReportSection.Image of(final String latex){
		Path file = CACHE.get(latex);
		if(file == null){
			file = render(latex);
			CACHE.put(latex, (file != null? file: FAILED));
		}
		return (file != null && file != FAILED? new ReportSection.Image(file, null, null, latex): null);
	}

	private static Path render(final String latex){
		try{
			final TeXIcon icon = new TeXFormula(latex).createTeXIcon(TeXConstants.STYLE_DISPLAY, FONT_SIZE);
			icon.setInsets(new Insets(PADDING, PADDING, PADDING, PADDING));
			final BufferedImage image = new BufferedImage(icon.getIconWidth(), icon.getIconHeight(), BufferedImage.TYPE_INT_ARGB);
			final Graphics2D g = image.createGraphics();
			try{
				g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				g.setColor(Color.BLACK);
				icon.paintIcon(new Component(){}, g, 0, 0);
			}
			finally{
				g.dispose();
			}

			if(directory == null){
				directory = TempDirectory.create("flef-math");
			}
			final Path file = directory.resolve("formula-" + (counter ++) + ".png");
			try{
				if(ImageIO.write(image, "png", file.toFile()))
					return file;
			}
			catch(final IOException | RuntimeException e){
				Files.deleteIfExists(file);
				throw e;
			}
			Files.deleteIfExists(file);
			return null;
		}
		catch(final IOException | RuntimeException e){
			//(a formula that is not valid LaTeX stays as code)
			return null;
		}
	}

}
