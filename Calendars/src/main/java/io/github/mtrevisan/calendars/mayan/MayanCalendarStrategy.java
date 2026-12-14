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
package io.github.mtrevisan.calendars.mayan;

import io.github.mtrevisan.calendars.astronomy.CalendarSeason;
import io.github.mtrevisan.calendars.gregorian.GregorianCalendarStrategy;
import io.github.mtrevisan.calendars.spi.CalendarConverterPlugin;
import io.github.mtrevisan.calendars.spi.CalendarMetadata;
import io.github.mtrevisan.calendars.spi.SeasonSolver;
import org.apache.commons.lang3.StringUtils;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


public class MayanCalendarStrategy implements CalendarConverterPlugin{

	/** The Goodman-Martínez-Thompson correlation (the default): 11 Aug 3114 BCE (proleptic Gregorian). */
	public static final long CORRELATION_GMT = 584_283L;
	/** The GMT correlation shifted by two days (lunar and eclipse alignment): 13 Aug 3114 BCE (proleptic Gregorian). */
	public static final long CORRELATION_GMT_PLUS_2 = 584_285L;
	/** The Spinden correlation (about 260 years earlier). */
	public static final long CORRELATION_SPINDEN = 489_384L;

	/** The constants have six digits; more is a typing mistake. */
	private static final int MAX_CORRELATION_DIGITS = 7;
	/** The correlation written after the date, in parentheses: a name ({@code GMT}, {@code GMT+2}, {@code Spinden}) or the constant. */
	private static final Pattern CORRELATION_SUFFIX = Pattern.compile("^(.*?)\\s*\\(\\s*([\\p{L}\\p{N}+ ]+?)\\s*\\)\\s*$");


	/**
	 * Converts a Mayan Long Count date (expressed as year = Baktun, month = Katun, day = Tun)
	 * into a Julian Day Number (JDN).
	 * <p>
	 * The date can end with the correlation constant, in parentheses ("13.0.0.0.0 (GMT+2)", "9.12.2.0.16 (Spinden)",
	 * "9.12.2.0.16 (584285)"); without it the GMT correlation is used. The constants are:
	 * <ul>
	 *   <li><b>584283</b> ({@code GMT}): Standard GMT (Goodman-Martínez-Thompson) correlation; epoch 11 Aug 3114 BCE (proleptic
	 *   Gregorian, which is 6 Sep 3114 BCE in the proleptic Julian calendar).</li>
	 *   <li><b>584285</b> ({@code GMT+2}): Astronomical GMT correlation (2-day shift for lunar/eclipse alignment); epoch 13 Aug 3114 BCE
	 *   (proleptic Gregorian).</li>
	 *   <li><b>489384</b> ({@code Spinden}): Spinden correlation (historical alternative shift).</li>
	 * </ul>
	 * The correlation applies to the Long Count only: the solar stations do not depend on it.
	 */
	@Override
	public long parseToJdn(final String rawDate){
		long correlation = CORRELATION_GMT;
		String date = rawDate;
		if(rawDate != null){
			final Matcher suffix = CORRELATION_SUFFIX.matcher(rawDate);
			if(suffix.matches()){
				correlation = correlationOf(suffix.group(2), rawDate);
				date = suffix.group(1);
			}
		}

		// 1. Unpack components using the specialized Unicode Mayan text parser
		final MayanDateInput input = MayanCalendarParser.parse(date);
		final int baktun = input.baktun();
		final int katun = input.katun();
		final int tun = input.tun();
		final int uinal = input.uinal();
		final int kin = input.kin();

		// 2. Evaluate tracking branch
		if(baktun < 0){
			// the kin holds the Gregorian year; the anchor is the first day of the month of the station in that year, as the
			// Gregorian parser does: the nearest solstice or equinox to the middle of the year would take the winter solstice of
			// the year before
			final long anchorJdn = GregorianCalendarStrategy.toJdn(kin, CalendarSeason.gregorianSeasonMonth(baktun), 1);
			return SeasonSolver.jdnNear(anchorJdn, baktun, "Mayan");
		}
		else{
			// STANDARD LINEAR LONG COUNT ARITHMETIC PATHWAY
			// Total days elapsed = Baktun*144000 + Katun*7200 + Tun*360 + Uinal*20 + Kin
			final long totalDays = baktun * 144000L
				+ katun * 7200L
				+ tun * 360L
				+ uinal * 20L
				+ kin;

			// Mayan Era correlation anchor (the GMT one is 11 August 3114 BCE proleptic Gregorian = JDN 584283L)
			return totalDays + correlation;
		}
	}

	private static long correlationOf(final String text, final String rawDate){
		final String name = StringUtils.deleteWhitespace(text).toLowerCase(Locale.ROOT);
		switch(name){
			case "gmt":
				return CORRELATION_GMT;
			case "gmt+2":
				return CORRELATION_GMT_PLUS_2;
			case "spinden":
				return CORRELATION_SPINDEN;
			default:
				if(StringUtils.isNumeric(name) && name.length() <= MAX_CORRELATION_DIGITS)
					return Long.parseLong(name);
				throw new IllegalArgumentException("Unknown Mayan correlation '" + text + "' (use GMT, GMT+2, Spinden or the constant): "
					+ rawDate);
		}
	}

	@Override
	public CalendarMetadata getMetadata(final String rawDate){
		if(rawDate == null)
			throw new IllegalArgumentException("The Mayan date is missing");

		return CalendarMetadata.createRawDate(rawDate);
	}

}
