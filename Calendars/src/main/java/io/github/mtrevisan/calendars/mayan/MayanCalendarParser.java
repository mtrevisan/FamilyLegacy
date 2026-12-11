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
import io.github.mtrevisan.calendars.text.ScriptText;
import org.apache.commons.lang3.StringUtils;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


/**
 * Parser for Mayan Long Count date notations and cardinal solar station expressions.
 * Implements safe, exception-free Unicode sequence properties.
 */
public final class MayanCalendarParser{

	// Only the names of the four cardinal directions of Yucatec Maya are accepted (chik'in west, nohol south, lik'in/lak'in east,
	// xaman north): the colour tokens (ek, kan, chac, sac, yax) have no authoritative source as names of a solar station
	private static final Map<String, Integer> STATIONS = new HashMap<>();
	static{
		// --- AUTUMN / WESTERN STATION (Chik'in / Aligned to Autumnal Equinox) ---
		register("chikin", CalendarSeason.SEASON_AUTUMN);		// Plain ASCII variant
		register("chik'in", CalendarSeason.SEASON_AUTUMN);		// Correct Mayan glottalized spelling
		register("chikin-k'in", CalendarSeason.SEASON_AUTUMN);	// Full phrase ("Where the sun enters/sets")
		register("chikkin", CalendarSeason.SEASON_AUTUMN);		// Common phonetic variant

		// --- WINTER / SOUTHERN STATION (Nohol / Aligned to Hibernal Solstice) ---
		register("nohol", CalendarSeason.SEASON_WINTER);			// Correct Mayan noun for "South"
		register("noohol", CalendarSeason.SEASON_WINTER);		// Classic epigraphic spelling variant

		// --- SPRING / EASTERN STATION (Lik'in / Aligned to Vernal Equinox) ---
		register("likin", CalendarSeason.SEASON_SPRING);			// Plain ASCII variant
		register("lik'in", CalendarSeason.SEASON_SPRING);		// Correct Mayan glottalized spelling
		register("lak'in", CalendarSeason.SEASON_SPRING);		// Classical epigraphic text variant

		// --- SUMMER / NORTHERN STATION (Xaman / Aligned to Estival Solstice) ---
		register("xaman", CalendarSeason.SEASON_SUMMER);
		register("shaman", CalendarSeason.SEASON_SUMMER);		// Modern phonetic Spanish spelling variant
	}

	/** The Tzolk'in day names (the index is the position in the cycle, from 0 for Imix) without glottal marks, with the common variants. */
	private static final Map<String, Integer> TZOLKIN_DAYS = new HashMap<>();
	/** The Haab' month names (the index is the position in the year, from 0 for Pop) without glottal marks, with the common variants. */
	private static final Map<String, Integer> HAAB_MONTHS = new HashMap<>();
	static{
		final String[][] tzolkin = {{"imix"}, {"ik"}, {"akbal"}, {"kan"}, {"chikchan", "chicchan"}, {"kimi", "cimi"}, {"manik"},
			{"lamat"}, {"muluk", "muluc"}, {"ok", "oc"}, {"chuwen", "chuen"}, {"eb"}, {"ben"}, {"ix"}, {"men"}, {"kib", "cib"},
			{"kaban", "caban"}, {"etznab"}, {"kawak", "cauac"}, {"ajaw", "ahau", "ahaw"}};
		for(int i = 0; i < tzolkin.length; i ++)
			for(final String name : tzolkin[i])
				TZOLKIN_DAYS.put(name, i);
		final String[][] haab = {{"pop"}, {"wo", "uo"}, {"sip", "zip"}, {"sotz", "zotz"}, {"sek", "tzec"}, {"xul"},
			{"yaxkin"}, {"mol"}, {"chen"}, {"yax"}, {"sak", "zac"}, {"keh", "ceh"}, {"mak", "mac"}, {"kankin"}, {"muwan", "muan"},
			{"pax"}, {"kayab"}, {"kumku", "cumku"}, {"wayeb", "uayeb"}};
		for(int i = 0; i < haab.length; i ++)
			for(final String name : haab[i])
				HAAB_MONTHS.put(name, i);
	}

	private static final String[] TZOLKIN_NAMES_DISPLAY = {"Imix", "Ik'", "Ak'bal", "K'an", "Chikchan", "Kimi", "Manik'", "Lamat",
		"Muluk", "Ok", "Chuwen", "Eb", "Ben", "Ix", "Men", "K'ib'", "Kab'an", "Etz'nab'", "Kawak", "Ajaw"};
	private static final String[] HAAB_NAMES_DISPLAY = {"Pop", "Wo'", "Sip", "Sotz'", "Sek", "Xul", "Yaxk'in", "Mol", "Ch'en", "Yax",
		"Sak'", "Keh", "Mak", "K'ank'in", "Muwan'", "Pax", "K'ayab'", "Kumk'u", "Wayeb'"};
	/** A Long Count followed by its Calendar Round: Tzolk'in number and name, Haab' day and month ("13.0.0.0.0 4 Ahau 3 Kankin"). */
	private static final Pattern CALENDAR_ROUND = Pattern.compile("([\\d.]+)\\s+(\\d{1,2})\\s+([\\p{L}']+)\\s+(\\d{1,2})\\s+([\\p{L}']+)");
	/** The Long Count 0.0.0.0.0 is 4 Ajaw 8 Kumk'u. */
	private static final int ZERO_TZOLKIN_NUMBER = 4;
	private static final int ZERO_TZOLKIN_DAY = 19;
	private static final int ZERO_HAAB_POSITION = 17 * 20 + 8;
	private static final int TZOLKIN_NUMBERS = 13;
	private static final int TZOLKIN_NAMES = 20;
	private static final int HAAB_DAYS = 365;
	private static final int HAAB_MONTH_DAYS = 20;
	private static final int DAYS_PER_KATUN = 7_200;
	private static final int DAYS_PER_BAKTUN = 144_000;
	private static final int DAYS_PER_TUN = 360;
	private static final int DAYS_PER_UINAL = 20;

	// Robust Unicode pattern handling custom text delimiters, spaces, dots, and numbers
	private static final Pattern DATE_PATTERN = Pattern.compile("(?:([\\p{L}\\p{M}\\s'-]+?)\\s+)?([\\d.]+)");

	/** The number of components of a Long Count (baktun, katun, tun, uinal, kin). */
	private static final int LONG_COUNT_COMPONENTS = 5;
	/** The number of katuns in a baktun, of tuns in a katun, and of kins in an uinal. */
	private static final int CYCLE_LENGTH = 20;
	/** The number of uinals in a tun. */
	private static final int UINALS_PER_TUN = 18;


	private static void register(final String name, final int station){
		ScriptText.register(STATIONS, name, station);
	}


	private MayanCalendarParser(){}


	/**
	 * @return the normalized names of the solar stations known by the parser
	 */
	public static Set<String> knownNames(){
		return Collections.unmodifiableSet(STATIONS.keySet());
	}

	/**
	 * Parses a raw Mayan string token sequence into a structural data container.
	 *
	 * @param rawDate The date expression (e.g., "13.0.0.0.0" or "Yax 2026")
	 * @return A configured MayanDateInput block carrying system parameters
	 * @throws IllegalArgumentException If text layout rules or token boundaries fail validation: a Long Count must have
	 * 	exactly five components, with the katun and the tun in 0-19, the uinal in 0-17, and the kin in 0-19
	 */
	public static MayanDateInput parse(final String rawDate){
		String normalized = ScriptText.normalize(rawDate);
		final Matcher round = CALENDAR_ROUND.matcher(normalized);
		final boolean hasRound = round.matches();
		if(hasRound)
			normalized = round.group(1);
		final Matcher matcher = DATE_PATTERN.matcher(normalized);

		if(!matcher.matches())
			throw new IllegalArgumentException("Invalid Mayan calendar string format: " + rawDate);

		final String stationGroup = matcher.group(1);
		final String numericGroup = matcher.group(2);

		if(stationGroup != null){
			// SEASONAL STATION PATHWAY (e.g., "Yax 2026")
			final String stationName = stationGroup.trim();
			final Integer stationFlag = STATIONS.get(stationName);

			if(stationFlag == null)
				throw new IllegalArgumentException("Unknown Mayan solar station or calendar token: " + stationName);
			if(!StringUtils.isNumeric(numericGroup))
				throw new IllegalArgumentException("A solar station needs a year: " + rawDate);

			// Store the flag inside the Baktun position, and the target Gregorian year in the Kin day position
			final int targetYear = ScriptText.parseNumber(numericGroup);
			return new MayanDateInput(stationFlag, 0, 0, 0, targetYear);
		}
		else{
			// STANDARD LONG COUNT PATHWAY (e.g., "13.0.0.0.0")
			final String[] components = StringUtils.splitPreserveAllTokens(numericGroup, '.');
			if(components.length != LONG_COUNT_COMPONENTS)
				throw new IllegalArgumentException("Standard Mayan Long Count expects exactly " + LONG_COUNT_COMPONENTS
					+ " components separated by dots: " + rawDate);
			for(final String component : components)
				if(!StringUtils.isNumeric(component))
					throw new IllegalArgumentException("Invalid component '" + component + "' in the Mayan Long Count: " + rawDate);

			final int baktun = ScriptText.parseNumber(components[0]);
			final int katun = ScriptText.parseNumber(components[1]);
			final int tun = ScriptText.parseNumber(components[2]);
			final int uinal = ScriptText.parseNumber(components[3]);
			final int kin = ScriptText.parseNumber(components[4]);
			if(katun >= CYCLE_LENGTH || tun >= CYCLE_LENGTH || uinal >= UINALS_PER_TUN || kin >= CYCLE_LENGTH)
				throw new IllegalArgumentException("Mayan Long Count component out of range (katun and tun 0-19, uinal 0-17, kin 0-19): "
					+ rawDate);

			if(hasRound)
				checkCalendarRound(round, baktun, katun, tun, uinal, kin, rawDate);
			return new MayanDateInput(baktun, katun, tun, uinal, kin);
		}
	}

	/**
	 * Checks the Tzolk'in and the Haab' written after a Long Count against the ones the Long Count gives: a mismatch is a sign of
	 * a transcription error, or of another correlation.
	 */
	private static void checkCalendarRound(final Matcher round, final int baktun, final int katun, final int tun, final int uinal,
			final int kin, final String rawDate){
		final long days = (long)baktun * DAYS_PER_BAKTUN + (long)katun * DAYS_PER_KATUN + (long)tun * DAYS_PER_TUN
			+ (long)uinal * DAYS_PER_UINAL + kin;
		final int tzolkinNumber = (int)Math.floorMod(ZERO_TZOLKIN_NUMBER - 1 + days, (long)TZOLKIN_NUMBERS) + 1;
		final int tzolkinDay = (int)Math.floorMod(ZERO_TZOLKIN_DAY + days, (long)TZOLKIN_NAMES);
		final int haab = (int)Math.floorMod(ZERO_HAAB_POSITION + days, (long)HAAB_DAYS);

		final Integer writtenDay = TZOLKIN_DAYS.get(StringUtils.remove(round.group(3), '\''));
		final Integer writtenMonth = HAAB_MONTHS.get(StringUtils.remove(round.group(5), '\''));
		if(writtenDay == null)
			throw new IllegalArgumentException("Unknown Tzolk'in day name '" + round.group(3) + "': " + rawDate);
		if(writtenMonth == null)
			throw new IllegalArgumentException("Unknown Haab' month name '" + round.group(5) + "': " + rawDate);

		final boolean tzolkinMatches = (Integer.parseInt(round.group(2)) == tzolkinNumber && writtenDay == tzolkinDay);
		final boolean haabMatches = (Integer.parseInt(round.group(4)) == haab % HAAB_MONTH_DAYS && writtenMonth == haab / HAAB_MONTH_DAYS);
		if(!tzolkinMatches || !haabMatches)
			throw new IllegalArgumentException("The Calendar Round does not match the Long Count (it is " + tzolkinNumber + " "
				+ tzolkinName(tzolkinDay) + " " + haab % HAAB_MONTH_DAYS + " " + haabMonthName(haab / HAAB_MONTH_DAYS) + "): "
				+ rawDate);
	}

	private static String tzolkinName(final int index){
		return TZOLKIN_NAMES_DISPLAY[index];
	}

	private static String haabMonthName(final int index){
		return HAAB_NAMES_DISPLAY[index];
	}

}
