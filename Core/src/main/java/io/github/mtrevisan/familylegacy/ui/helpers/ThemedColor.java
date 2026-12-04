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
package io.github.mtrevisan.familylegacy.ui.helpers;

import java.awt.Color;


/**
 * A colour of a light palette that turns into its dark counterpart when the dark theme is in use. The views paint with palettes of their
 * own (paper, beige, dark brown text): written once as light colours, they read in the dark theme too, with no change to the code that
 * paints, because every component of the colour is looked up when it is painted, not when the colour is made.
 * <p>
 * The dark counterpart keeps the hue and turns the lightness upside down, within the range of a dark theme: a near white background
 * becomes a dark one, dark text becomes light text, and the mid tones (the colours of the bars, of the roles) stay where they are.
 */
public final class ThemedColor extends Color{

	/** The darkest lightness of a dark colour (a light background turns into it). */
	private static final double DARK_FLOOR = 0.17;
	/** How much of the lightness range is left to the dark colours. */
	private static final double DARK_RANGE = 0.70;


	private ThemedColor(final int red, final int green, final int blue, final int alpha){
		super(red, green, blue, alpha);
	}


	/** @param rgb	The colour as {@code 0xRRGGBB}, opaque. */
	public static ThemedColor of(final int rgb){
		return new ThemedColor((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, 255);
	}

	public static ThemedColor of(final int red, final int green, final int blue){
		return new ThemedColor(red, green, blue, 255);
	}

	public static ThemedColor of(final int red, final int green, final int blue, final int alpha){
		return new ThemedColor(red, green, blue, alpha);
	}

	public static ThemedColor of(final Color color){
		return new ThemedColor(color.getRed(), color.getGreen(), color.getBlue(), color.getAlpha());
	}


	@Override
	public int getRed(){
		return (getRGB() >> 16) & 0xFF;
	}

	@Override
	public int getGreen(){
		return (getRGB() >> 8) & 0xFF;
	}

	@Override
	public int getBlue(){
		return getRGB() & 0xFF;
	}

	@Override
	public int getAlpha(){
		return (getRGB() >> 24) & 0xFF;
	}

	/** The colour as made (the light one) is what the field of {@link Color} holds: it is read by {@code super.getRGB()} alone. */
	@Override
	public int getRGB(){
		final int light = super.getRGB();
		if(!ThemeColors.isDark())
			return light;

		final int dark = darkOf((light >> 16) & 0xFF, (light >> 8) & 0xFF, light & 0xFF);
		return (light & 0xFF000000) | (dark & 0xFFFFFF);
	}

	/** @return	The dark counterpart of a light colour ({@code 0xRRGGBB}). */
	static int darkOf(final int red, final int green, final int blue){
		final float[] hsb = Color.RGBtoHSB(red, green, blue, null);
		//HSB brightness is not lightness: the lightness of the colour is what is turned upside down
		final double max = Math.max(red, Math.max(green, blue)) / 255.;
		final double min = Math.min(red, Math.min(green, blue)) / 255.;
		final double lightness = (max + min) / 2.;
		final double darkLightness = DARK_FLOOR + DARK_RANGE * (1. - lightness);
		final double delta = max - min;
		//what is kept is the chroma (how far from grey), not the saturation: a pale beige is a little warm, and its dark counterpart must
		//stay a little warm, not turn into a saturated brown; a little less than before, as the colours on a dark background look louder
		final double darkChroma = delta * 0.85;
		final double room = 1. - Math.abs(2. * darkLightness - 1.);
		final double darkSaturation = (room <= 0.? 0.: Math.min(1., darkChroma / room));
		return hslToRgb(hsb[0], darkSaturation, darkLightness);
	}

	private static int hslToRgb(final double hue, final double saturation, final double lightness){
		final double chroma = (1. - Math.abs(2. * lightness - 1.)) * saturation;
		final double sector = (hue * 6.) % 6.;
		final double x = chroma * (1. - Math.abs(sector % 2. - 1.));
		double r = 0., g = 0., b = 0.;
		if(sector < 1.){
			r = chroma;
			g = x;
		}
		else if(sector < 2.){
			r = x;
			g = chroma;
		}
		else if(sector < 3.){
			g = chroma;
			b = x;
		}
		else if(sector < 4.){
			g = x;
			b = chroma;
		}
		else if(sector < 5.){
			r = x;
			b = chroma;
		}
		else{
			r = chroma;
			b = x;
		}
		final double m = lightness - chroma / 2.;
		return (toByte(r + m) << 16) | (toByte(g + m) << 8) | toByte(b + m);
	}

	private static int toByte(final double value){
		return (int)Math.round(Math.clamp(value, 0., 1.) * 255.);
	}

	@Override
	public boolean equals(final Object other){
		return (other instanceof Color color && color.getRGB() == getRGB());
	}

	@Override
	public int hashCode(){
		return getRGB();
	}

}
