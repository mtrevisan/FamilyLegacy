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
package io.github.mtrevisan.familylegacy.io.grammar.typedefinitions;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import org.apache.commons.lang3.StringUtils;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.IllformedLocaleException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


/**
 * The checks of the scalar types (the aliases of the protocol: {@code Id}, {@code DateTime}, {@code Duration}...). Every check is cheap
 * (a precompiled pattern, then at most a parse), because it is run for each value of a file that can have millions.
 */
public final class ScalarChecks{

	/** The aliases of the protocol that have a check. */
	public static final String TYPE_ID = "Id";
	public static final String TYPE_DATE_TIME = "DateTime";
	public static final String TYPE_DURATION = "Duration";
	public static final String TYPE_URI = "Uri";
	public static final String TYPE_LOCALE_CODE = "LocaleCode";
	public static final String TYPE_SEMVER = "SemVer";
	public static final String TYPE_COORD = "Coord";
	public static final String TYPE_INT = "Int";

	/** {@code [A-Za-z][A-Za-z0-9_-]*}. */
	private static final Pattern ID = Pattern.compile("[A-Za-z][A-Za-z0-9_-]*");
	/** ISO 8601: date, time and mandatory offset from UTC ({@code Z} or {@code ±hh:mm}). */
	private static final Pattern DATE_TIME = Pattern.compile("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(?:[.,]\\d+)?(?:Z|[+-]\\d{2}:\\d{2})");
	/** ISO 8601 duration: at least one component, and a time part (after the {@code T}) with at least one component. */
	private static final Pattern DURATION = Pattern.compile(
		"P(?!$)(?:\\d+Y)?(?:\\d+M)?(?:\\d+W)?(?:\\d+D)?(?:T(?=\\d)(?:\\d+H)?(?:\\d+M)?(?:\\d+(?:[.,]\\d+)?S)?)?");
	/** The grammar of <a href="https://semver.org">semver</a> (the one that it proposes as a regular expression). */
	private static final Pattern SEMVER = Pattern.compile("(0|[1-9]\\d*)\\.(0|[1-9]\\d*)\\.(0|[1-9]\\d*)"
		+ "(?:-((?:0|[1-9]\\d*|\\d*[a-zA-Z-][0-9a-zA-Z-]*)(?:\\.(?:0|[1-9]\\d*|\\d*[a-zA-Z-][0-9a-zA-Z-]*))*))?"
		+ "(?:\\+([0-9a-zA-Z-]+(?:\\.[0-9a-zA-Z-]+)*))?");
	/**
	 * ISO 6709 (latitude and longitude, in degrees, degrees and minutes or degrees, minutes and seconds, with an optional fraction and
	 * altitude and the reference system): {@code +45.4386+012.3352/}.
	 */
	private static final Pattern COORD_ISO_6709 = Pattern.compile(
		"([+-])(\\d{2})(?:(\\d{2})(\\d{2})?)?(\\.\\d+)?([+-])(\\d{3})(?:(\\d{2})(\\d{2})?)?(\\.\\d+)?(?:[+-]\\d+(?:\\.\\d+)?)?"
		+ "(?:CRS[A-Za-z0-9_]+)?/?");
	/** The forms with the hemispheres ({@code N45.65 E12.21}) or two plain decimals ({@code 45.65, 12.21}), that the application reads. */
	private static final Pattern COORD_DECIMAL = Pattern.compile(
		"\\s*([NS])?\\s*([+-]?\\d+(?:\\.\\d+)?)\\s*°?\\s*([NS])?[,\\s]*([EW])?\\s*([+-]?\\d+(?:\\.\\d+)?)\\s*°?\\s*([EW])?\\s*/?\\s*",
		Pattern.CASE_INSENSITIVE);
	private static final int MAX_LATITUDE = 90;
	private static final int MAX_LONGITUDE = 180;


	private ScalarChecks(){}


	/**
	 * @param type	The name of the type (an alias of the protocol).
	 * @param value	The value ({@code null} or blank: there is nothing to check, the emptiness is told elsewhere).
	 * @return	Why the value is not a value of the type ({@code null} if it is, or if the type has no check).
	 */
	public static String problem(final String type, final String value){
		if(StringUtils.isBlank(value))
			return null;

		return switch(type){
			case TYPE_ID -> (ID.matcher(value).matches()? null: I18N.t("text.validate.scalar.id"));
			case TYPE_DATE_TIME -> (isDateTime(value)? null: I18N.t("text.validate.scalar.date_time"));
			case TYPE_DURATION -> (DURATION.matcher(value).matches()? null: I18N.t("text.validate.scalar.duration"));
			//a path of the file system is not an error: it is a warning (see isLocalPath)
			case TYPE_URI -> (isUri(value) || isLocalPath(value)? null: I18N.t("text.validate.scalar.uri"));
			case TYPE_LOCALE_CODE -> (isLocaleCode(value)? null: I18N.t("text.validate.scalar.locale"));
			case TYPE_SEMVER -> (SEMVER.matcher(value).matches()? null: I18N.t("text.validate.scalar.semver"));
			case TYPE_COORD -> (isCoordinates(value)? null: I18N.t("text.validate.scalar.coord"));
			case TYPE_INT -> (isInteger(value)? null: I18N.t("text.validate.scalar.int"));
			default -> null;
		};
	}

	/** @return	Whether the text is a date and time with a mandatory offset from UTC, and a real date. */
	public static boolean isDateTime(final String value){
		if(!DATE_TIME.matcher(value).matches())
			return false;

		try{
			OffsetDateTime.parse(value.replace(',', '.'));

			return true;
		}
		catch(final DateTimeParseException ignored){
			return false;
		}
	}

	/**
	 * @return	Whether the text is not a URI, but looks like a path of the file system of the user: a Windows drive, a backslash or a space
	 * 	(e.g. {@code C:\photos\a b.jpg}). The protocol wants a URI ({@code file:///C:/photos/a%20b.jpg}), but it is not worth an error.
	 */
	public static boolean isLocalPath(final String value){
		if(StringUtils.isBlank(value) || isUri(value))
			return false;

		return (value.indexOf('\\') >= 0 || value.indexOf(' ') >= 0 || (value.length() > 1 && Character.isLetter(value.charAt(0))
			&& value.charAt(1) == ':'));
	}

	private static boolean isUri(final String value){
		try{
			new URI(value);

			return true;
		}
		catch(final URISyntaxException ignored){
			return false;
		}
	}

	@SuppressWarnings("WriteOnlyObject")
	private static boolean isLocaleCode(final String value){
		try{
			//the builder is used only for its validation: setLanguageTag throws on a malformed tag, nothing is read back from it
			new Locale.Builder()
				.setLanguageTag(value);

			return true;
		}
		catch(final IllformedLocaleException ignored){
			return false;
		}
	}

	private static boolean isInteger(final String value){
		final String text = value.strip();
		int start = 0;
		if(text.charAt(0) == '-' || text.charAt(0) == '+')
			start = 1;
		if(start == text.length() || text.length() - start > 18)
			return false;

		for(int i = start; i < text.length(); i ++)
			if(text.charAt(i) < '0' || text.charAt(i) > '9')
				return false;
		return true;
	}

	/** @return	whether the degrees, minutes, seconds (and the decimal part of the last one) make an angle that is not over the maximum. */
	private static boolean isValidAngle(final String degrees, final String minutes, final String seconds, final String fraction,
			final int maximum){
		final int degree = Integer.parseInt(degrees);
		final int minute = (minutes != null? Integer.parseInt(minutes): 0);
		final int second = (seconds != null? Integer.parseInt(seconds): 0);
		if(degree > maximum || minute >= 60 || second >= 60)
			return false;

		//(at the maximum nothing more is allowed: 90 degrees and a half is not a latitude)
		return (degree < maximum || minute == 0 && second == 0 && (fraction == null || StringUtils.containsOnly(fraction, ".0")));
	}

	private static boolean isCoordinates(final String value){
		final String text = value.strip();
		final Matcher iso = COORD_ISO_6709.matcher(text);
		if(iso.matches())
			return (isValidAngle(iso.group(2), iso.group(3), iso.group(4), iso.group(5), MAX_LATITUDE)
				&& isValidAngle(iso.group(7), iso.group(8), iso.group(9), iso.group(10), MAX_LONGITUDE));

		final Matcher decimal = COORD_DECIMAL.matcher(text);
		if(!decimal.matches())
			return false;

		try{
			return (Math.abs(Double.parseDouble(decimal.group(2))) <= MAX_LATITUDE
				&& Math.abs(Double.parseDouble(decimal.group(5))) <= MAX_LONGITUDE);
		}
		catch(final NumberFormatException ignored){
			return false;
		}
	}

}
