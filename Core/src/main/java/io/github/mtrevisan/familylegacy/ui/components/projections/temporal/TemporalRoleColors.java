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
package io.github.mtrevisan.familylegacy.ui.components.projections.temporal;

import io.github.mtrevisan.familylegacy.colors.ColorPalette;
import io.github.mtrevisan.familylegacy.colors.ColorRole;
import io.github.mtrevisan.familylegacy.colors.ColorTheme;
import io.github.mtrevisan.familylegacy.temporal.TemporalDrawing;
import io.github.mtrevisan.familylegacy.ui.helpers.ThemedColor;
import org.apache.commons.lang3.StringUtils;

import java.awt.Color;


/**
 * The color of a membership bar, by role: the same role always has the same color (the role is free text in the protocol, so the
 * color is taken from a palette by the role itself, without case: two roles can still share a color, the legend of the group views
 * shows the roles that are on the screen).
 */
public final class TemporalRoleColors{

	/** The color of a membership without a role. */
	public static final Color NO_ROLE = ThemedColor.of(ColorPalette.rgb(ColorRole.TRACK_NO_ROLE));

	private static final Color[] PALETTE = new Color[ColorTheme.CATEGORICAL_COUNT];

	static{
		//the colours of the theme in use (chosen when the application starts)
		for(int i = 0; i < PALETTE.length; i ++)
			PALETTE[i] = new Color(ColorPalette.categorical(i));
	}


	private TemporalRoleColors(){}


	/**
	 * @param role	The role of the membership (can be {@code null}).
	 * @return	The color of the role: always the same one for the same role, whatever its case.
	 */
	public static Color of(final String role){
		if(StringUtils.isBlank(role))
			return NO_ROLE;

		//(the same rule as in the SVG and PDF of the timelines)
		return PALETTE[TemporalDrawing.roleIndex(role)];
	}

}
