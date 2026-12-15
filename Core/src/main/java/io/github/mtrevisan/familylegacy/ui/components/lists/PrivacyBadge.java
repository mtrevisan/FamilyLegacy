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

import io.github.mtrevisan.familylegacy.colors.ColorPalette;
import io.github.mtrevisan.familylegacy.colors.ColorRole;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.privacy.PrivacyLevel;
import io.github.mtrevisan.familylegacy.privacy.PrivacyResolver;
import io.github.mtrevisan.familylegacy.ui.helpers.ThemedColor;
import org.apache.commons.lang3.StringUtils;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.Locale;


/**
 * A small padlock that marks a restricted (amber) or confidential (red, with a keyhole) record; a filled lock when the restriction is
 * declared by the record, an open outline when it is inherited or presumed (a living person, a national id).
 */
public final class PrivacyBadge implements Icon{

	private static final BasicStroke STROKE_1 = new BasicStroke(1f);
	private static final BasicStroke STROKE_15 = new BasicStroke(1.5f);
	private static final BasicStroke STROKE_2 = new BasicStroke(2f);


	private static final int WIDTH = 10;
	private static final int HEIGHT = 12;
	private static final Color RESTRICTED_COLOR = ThemedColor.of(ColorPalette.rgb(ColorRole.PRIVACY_RESTRICTED));
	private static final Color CONFIDENTIAL_COLOR = ThemedColor.of(ColorPalette.rgb(ColorRole.PRIVACY_CONFIDENTIAL));


	private final PrivacyLevel level;
	private final boolean declared;


	private PrivacyBadge(final PrivacyLevel level, final boolean declared){
		this.level = level;
		this.declared = declared;
	}


	/**
	 * The badge for the privacy of a record.
	 *
	 * @param privacy	The effective privacy.
	 * @return	The badge, or {@code null} when there is no restriction to signal.
	 */
	public static PrivacyBadge of(final PrivacyResolver.Effective privacy){
		return (privacy != null && privacy.isRestricted()
			? new PrivacyBadge(privacy.level(), privacy.origin() == PrivacyResolver.Origin.DECLARED)
			: null);
	}

	/**
	 * Draws a ring around a marker of a restricted (amber) or confidential (red) record: the padlock is too big for a
	 * marker. Nothing is drawn when there is no restriction.
	 *
	 * @param g	The graphics.
	 * @param privacy	The effective privacy of the record the marker stands for.
	 * @param centerX	The x of the center of the marker.
	 * @param centerY	The y of the center of the marker.
	 * @param radius	The radius of the marker; the ring is drawn just outside it.
	 */
	public static void paintRing(final Graphics2D g, final PrivacyResolver.Effective privacy, final int centerX,
			final int centerY, final int radius){
		if(privacy == null || !privacy.isRestricted())
			return;

		final Graphics2D g2 = (Graphics2D)g.create();
		try{
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setColor(privacy.level() == PrivacyLevel.CONFIDENTIAL? CONFIDENTIAL_COLOR: RESTRICTED_COLOR);
			g2.setStroke(STROKE_2);
			final int ringRadius = radius + 2;
			g2.drawOval(centerX - ringRadius, centerY - ringRadius, 2 * ringRadius, 2 * ringRadius);
			//confidential: a second ring (the colour is not the only sign of the level)
			if(privacy.level() == PrivacyLevel.CONFIDENTIAL){
				final int outer = ringRadius + 3;
				g2.setStroke(STROKE_1);
				g2.drawOval(centerX - outer, centerY - outer, 2 * outer, 2 * outer);
			}
		}
		finally{
			g2.dispose();
		}
	}

	/** The tooltip text describing the privacy, or {@code null} when there is no restriction. */
	public static String tooltip(final PrivacyResolver.Effective privacy){
		if(privacy == null || !privacy.isRestricted())
			return null;

		final StringBuilder sb = new StringBuilder(I18N.t("enum.privacy.level." + privacy.level().name().toLowerCase(Locale.ROOT)));
		switch(privacy.origin()){
			case INHERITED -> sb.append(' ').append(I18N.t("text.privacy.origin.inherited"));
			case LIVING_PERSON -> sb.append(' ').append(I18N.t("text.privacy.origin.living_person"));
			case NATIONAL_ID -> sb.append(' ').append(I18N.t("text.privacy.origin.national_id"));
			default -> {}
		}
		if(StringUtils.isNotBlank(privacy.reason()))
			sb.append(", ")
				.append(I18N.t("enum.privacy.reason." + privacy.reason(), privacy.reason()));
		if(StringUtils.isNotBlank(privacy.expires()))
			sb.append(", ")
				.append(I18N.tf("text.privacy.until", privacy.expires()));
		return sb.toString();
	}


	@Override
	public void paintIcon(final Component c, final Graphics g, final int x, final int y){
		final Graphics2D g2 = (Graphics2D)g.create();
		try{
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setColor(level == PrivacyLevel.CONFIDENTIAL? CONFIDENTIAL_COLOR: RESTRICTED_COLOR);
			g2.setStroke(STROKE_15);

			//shackle
			g2.drawArc(x + 2, y, WIDTH - 4, 8, 0, 180);
			g2.drawLine(x + 2, y + 4, x + 2, y + 6);
			if(declared)
				g2.drawLine(x + WIDTH - 3, y + 4, x + WIDTH - 3, y + 6);

			//body
			if(declared)
				g2.fillRoundRect(x, y + 5, WIDTH, HEIGHT - 5, 2, 2);
			else
				g2.drawRoundRect(x, y + 5, WIDTH - 1, HEIGHT - 6, 2, 2);

			//confidential: a keyhole in the body (the colour is not the only sign of the level)
			if(level == PrivacyLevel.CONFIDENTIAL){
				if(declared)
					g2.setColor((c != null && c.getBackground() != null)? c.getBackground(): Color.WHITE);
				g2.setStroke(STROKE_1);
				final int cx = x + (WIDTH >> 1);
				g2.fillOval(cx - 1, y + 7, 3, 3);
				g2.drawLine(cx, y + 9, cx, y + HEIGHT - 2);
			}
		}
		finally{
			g2.dispose();
		}
	}

	@Override
	public int getIconWidth(){
		return WIDTH;
	}

	@Override
	public int getIconHeight(){
		return HEIGHT;
	}

}
