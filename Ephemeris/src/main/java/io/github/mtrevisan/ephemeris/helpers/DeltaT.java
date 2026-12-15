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
package io.github.mtrevisan.ephemeris.helpers;

import org.apache.commons.lang3.StringUtils;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;


/**
 * ΔT = TT − UT1, the difference between Terrestrial Time (a uniform atomic
 * time scale) and Universal Time (a time scale tied to the Earth's rotation).
 *
 * <p>ΔT is needed whenever a civil (UT) instant must be converted to the
 * dynamical time at which an ephemeris is evaluated. An error of one second
 * in ΔT shifts the Moon's longitude by about 0.55 arcseconds, which can
 * move a new-moon instant by roughly half a second; an error of one minute
 * is enough to change the civil day on which a new moon or a solar term
 * falls when the event lies close to midnight.</p>
 *
 * <p><b>Three sources, in decreasing order of priority.</b></p>
 *
 * <ol>
 *   <li><b>IERS observed table</b> — monthly samples from February 1973 to
 *       the present, loaded from {@code /deltat.data}. These are the
 *       most accurate values available: they are derived directly from
 *       VLBI, satellite laser ranging and GPS observations, not from any
 *       lunar model.</li>
 *
 *   <li><b>Stephenson-Morrison-Hohenkerk spline</b> — the cubic spline
 *       published as Addendum 2020 to <i>Measurement of the Earth's
 *       Rotation: 720 BC to AD 2015</i>, loaded from
 *       {@code /Table-S15.2020.txt}. The spline covers −720 to +2019 with
 *       an uncertainty that varies from a few seconds in the telescopic
 *       era to a few tens of seconds in antiquity.</li>
 *
 *   <li><b>Espenak-Meeus polynomials</b> — the piecewise-polynomial
 *       approximation from the NASA Five Millennium Canon of Solar
 *       Eclipses, valid from −1999 to +3000. Used only outside the spline
 *       range.</li>
 * </ol>
 *
 * <p><b>Continuity.</b> The sources disagree by a few seconds at
 * their boundaries. Between the polynomial and the spline (at the start of the
 * spline) the value returned by {@link #deltaTSeconds(double)} is a weighted
 * average of the two sources, with the weight computed by a cubic Hermite
 * smoothstep, over {@link #TAPER_YEARS} years on either side of it. The observations
 * of the IERS table are never altered: below the table the spline is used
 * alone (a step of a fraction of a second at its start), and above it the
 * polynomial is shifted to start from the last observation, the shift fading
 * out over {@link #EXTRAPOLATION_FADE_YEARS} years, so the value is continuous
 * at the end of the table.</p>
 *
 * <p><b>Lunar secular acceleration.</b> The Espenak-Meeus polynomials
 * assume a tidal acceleration of −26.0″/cy², the S/M/H spline the lunar laser
 * ranging value, −25.85″/cy² (the one of the DE430 ephemeris, as in the HMNAO
 * table). The ELP/MPP02 lunar theory used by {@link io.github.mtrevisan.ephemeris.engine.MoonPosition}
 * adopts −25.858″/cy². To keep historical values consistent with the
 * lunar ephemeris, a correction {@code −0.91072·(n_ELP − n_source)·u²}
 * seconds, with {@code u = (y−1955)/100}, is added to the polynomial and
 * spline branches (−0.12932·u² and +0.0073·u² respectively). The correction is not
 * applied to the IERS branch, because those values are direct
 * observations of the Earth's rotation and do not depend on any lunar
 * model.</p>
 *
 * <p><b>References.</b></p>
 * <ul>
 *   <li>Morrison, L. V., Stephenson, F. R., Hohenkerk, C. Y., Zawilski, M.,
 *       <i>Addendum 2020 to 'Measurement of the Earth's Rotation: 720 BC
 *       to AD 2015'</i>, Proc. R. Soc. A 478 (2021).</li>
 *   <li>Espenak, F. &amp; Meeus, J., <i>Five Millennium Canon of Solar
 *       Eclipses</i>, NASA/TP-2006-214141 (2006).</li>
 *   <li>IERS Bulletin A — monthly Earth orientation parameters.</li>
 * </ul>
 */
public final class DeltaT{

	/* ======================================================================
	 *                          Constants
	 * ====================================================================== */

	/** Classpath resource for the IERS monthly table. */
	private static final String IERS_RESOURCE = "/deltat.data";

	/** Classpath resource for the Stephenson-Morrison-Hohenkerk spline. */
	private static final String SPLINE_RESOURCE = "/Table-S15.2020.txt";

	/**
	 * Half-width, in years, of the transition zone between two adjacent
	 * sources. Inside {@code [boundary − TAPER_YEARS, boundary + TAPER_YEARS]}
	 * the two sources are blended with a cubic Hermite weight, giving a
	 * C¹-continuous curve. Outside, each source is used alone.
	 *
	 * <p>Ten years is a compromise: long enough that the taper's slope
	 * never exceeds the natural rate of change of ΔT (about one second
	 * per year), and short enough that the transition completes within a
	 * human generation.</p>
	 */
	private static final double TAPER_YEARS = 10.;

	/** The lunar tidal acceleration of ELP/MPP02 [″/cy²]. */
	private static final double ELP_TIDAL_ACCELERATION = -25.858;
	/** The lunar tidal acceleration of the Espenak-Meeus polynomials [″/cy²]. */
	private static final double POLYNOMIAL_TIDAL_ACCELERATION = -26.;
	/** The lunar tidal acceleration of the S/M/H spline (lunar laser ranging, DE430) [″/cy²]. */
	private static final double SPLINE_TIDAL_ACCELERATION = -25.85;
	/** The years over which the anchoring of the extrapolation to the last observation fades out. */
	private static final double EXTRAPOLATION_FADE_YEARS = 100.;


	/* ======================================================================
	 *                          IERS data
	 * ====================================================================== */

	/**
	 * A single IERS observation: the instant (0h UT of the first day of the month) as a decimal year, and
	 * the corresponding ΔT in seconds.
	 */
	private record IersSample(double decimalYear, double deltaT){}


	private static final List<IersSample> IERS_SAMPLES;
	private static final double IERS_START;
	private static final double IERS_END;


	/* ======================================================================
	 *                          Stephenson-Morrison-Hohenkerk spline
	 * ====================================================================== */

	/**
	 * One row of the S/M/H spline table: the boundaries of the interval,
	 * plus the four cubic coefficients {@code a_0..a_3}. The polynomial is
	 * evaluated in the normalized variable
	 * {@code t = (Y − K_i) / (K_{i+1} − K_i)}.
	 */
	private record SplineRow(double kStart, double kEnd,
									 double a0, double a1, double a2, double a3){
	}


	private static final List<SplineRow> SPLINE_ROWS;
	private static final double SPLINE_START;
	private static final double SPLINE_END;


	/* ======================================================================
	 *                          Static initialization
	 * ====================================================================== */

	static{
		// IERS table
		List<IersSample> iers;
		try(final InputStream in = DeltaT.class.getResourceAsStream(IERS_RESOURCE)){
			if(in == null)
				throw new IllegalStateException("Missing Delta T resource " + IERS_RESOURCE);

			iers = parseIERSFile(in);
		}
		catch(final IOException e){
			throw new UncheckedIOException("Cannot read the IERS table", e);
		}
		IERS_SAMPLES = iers;
		if(iers.isEmpty())
			throw new IllegalStateException("Empty Delta T resource " + IERS_RESOURCE);
		IERS_START = iers.getFirst().decimalYear();
		IERS_END = iers.getLast().decimalYear();

		// S/M/H spline table
		List<SplineRow> spline;
		try(final InputStream in = DeltaT.class.getResourceAsStream(SPLINE_RESOURCE)){
			if(in == null)
				throw new IllegalStateException("Missing Delta T resource " + SPLINE_RESOURCE);

			spline = parseSplineFile(in);
		}
		catch(final IOException e){
			throw new UncheckedIOException("Cannot read the S/M/H spline", e);
		}
		SPLINE_ROWS = spline;
		if(spline.isEmpty())
			throw new IllegalStateException("Empty Delta T resource " + SPLINE_RESOURCE);
		SPLINE_START = spline.getFirst().kStart();
		SPLINE_END = spline.getLast().kEnd();
	}


	private DeltaT(){
	}


	/* ======================================================================
	 *                          Public API
	 * ====================================================================== */

	/**
	 * Returns ΔT in seconds for the given Julian Day Number in UT.
	 */
	public static double deltaTSecondsFromJd(final double jdUt){
		final double decimalYear = jdToDecimalYear(jdUt);
		return deltaTSeconds(decimalYear);
	}

	/**
	 * Returns ΔT in seconds at the given instant, expressed as a decimal
	 * year (e.g. 1980.083 for 1980-01-31 00:00 UT). The value is taken
	 * from the highest-priority source whose range contains the instant,
	 * and smoothly blended with the neighbouring source within
	 * {@link #TAPER_YEARS} years of each boundary.
	 *
	 * @param decimalYear the year with fractional part
	 * @return ΔT [seconds]
	 */
	public static double deltaTSeconds(final double decimalYear){
		// ------------------------------------------------------------------
		// IERS region: the highest-priority source, with a smooth blend
		// toward the spline just below the start and toward the polynomial
		// just above the end (see the anchored extrapolation).
		// ------------------------------------------------------------------
		// The observations are never altered. Below the table the spline is used alone (it agrees with the observations
		// within a fraction of a second, so the step at the start of the table is small); above it the extrapolation is
		// anchored to the last observation.
		if(decimalYear >= IERS_START && decimalYear <= IERS_END)
			return iersValue(decimalYear);
		if(decimalYear > IERS_END)
			return anchoredExtrapolation(decimalYear);

		// ------------------------------------------------------------------
		// Spline region: used below the IERS range (the years above it are already handled), with a smooth blend at its lower
		// boundary (poly -> spline).
		// ------------------------------------------------------------------
		if(decimalYear >= SPLINE_START - TAPER_YEARS){
			if(decimalYear < SPLINE_START + TAPER_YEARS)
				return blend(decimalYear, SPLINE_START - TAPER_YEARS, SPLINE_START + TAPER_YEARS,
					DeltaT::polynomialValueCorrected, DeltaT::splineValueCorrected);
			return splineValueCorrected(decimalYear);
		}

		// ------------------------------------------------------------------
		// Deep past or far future: the polynomial is the only available
		// source. Its range covers −1999 to +3000, and it is extrapolated
		// beyond.
		// ------------------------------------------------------------------
		return polynomialValueCorrected(decimalYear);
	}


	/**
	 * An order of magnitude of the uncertainty of ΔT, from the accuracy of the sources (IERS observations, then the
	 * Stephenson-Morrison-Hohenkerk analysis of the historical observations, then the extrapolation of the long-term
	 * parabola): it tells how far an event computed in UT can be from the true one. Near midnight, or when it is larger than the
	 * distance of the event from midnight, the civil day of the event is not certain.
	 *
	 * @param decimalYear the year with fractional part
	 * @return the approximate uncertainty (one standard deviation) of ΔT [seconds]
	 */
	public static double deltaTUncertaintySeconds(final double decimalYear){
		if(decimalYear >= IERS_START && decimalYear <= IERS_END)
			return 0.01;
		if(decimalYear > IERS_END)
			//the extrapolation of the Earth rotation: about 0.1 s now, growing with the square of the distance
			return 0.1 + 0.5 * sq((decimalYear - IERS_END) / 10.);
		if(decimalYear >= 1900.)
			return 0.1;
		if(decimalYear >= 1800.)
			return 1.;
		if(decimalYear >= 1600.)
			return 3.;
		if(decimalYear >= 1000.)
			return 15.;
		if(decimalYear >= 0.)
			return 60.;
		if(decimalYear >= -720.)
			return 120.;
		//outside the observations the long-term parabola is all there is: the error grows with the square of the time from them
		return 120. + 0.02 * sq(decimalYear + 720.);
	}

	/**
	 * @param jdUt the Julian Date (UT)
	 * @return the approximate uncertainty (one standard deviation) of ΔT [seconds]
	 * @see #deltaTUncertaintySeconds(double)
	 */
	public static double deltaTUncertaintySecondsFromJd(final double jdUt){
		return deltaTUncertaintySeconds(jdToDecimalYear(jdUt));
	}


	/* ======================================================================
	 *                          Blending
	 * ====================================================================== */

	/**
	 * Blends two sources around a boundary using a cubic Hermite smoothstep
	 * weight. The result equals {@code left(y)} at {@code from},
	 * {@code right(y)} at {@code to}, and their weighted
	 * average in between. Because the smoothstep has zero derivative at
	 * both endpoints and the formula is symmetric, the resulting curve is
	 * C¹-continuous at every point, including the boundary itself.
	 */
	private static double blend(final double y, final double from, final double to,
		final DoubleUnaryOperator left, final DoubleUnaryOperator right){
		final double t = (y - from) / (to - from);
		final double tc = (t < 0.? 0.: Math.min(t, 1.));
		final double w = tc * tc * (3. - 2. * tc);
		return (1. - w) * left.applyAsDouble(y) + w * right.applyAsDouble(y);
	}


	/* ======================================================================
	 *                          IERS evaluation
	 * ====================================================================== */

	/**
	 * Linear interpolation between the two IERS samples that bracket the
	 * given decimal year. Outside the table, the endpoint values are
	 * returned, which is what the blend expects when the boundary is
	 * exactly at the table edge.
	 */
	private static double iersValue(final double y){
		final double yc = Math.clamp(y, IERS_START, IERS_END);

		int lo = 0;
		int hi = IERS_SAMPLES.size() - 1;
		while(hi - lo > 1){
			final int mid = (lo + hi) >>> 1;
			if(IERS_SAMPLES.get(mid).decimalYear() <= yc)
				lo = mid;
			else
				hi = mid;
		}

		final IersSample a = IERS_SAMPLES.get(lo);
		final IersSample b = IERS_SAMPLES.get(hi);
		final double span = b.decimalYear() - a.decimalYear();
		if(span <= 0.)
			return a.deltaT();

		final double t = (yc - a.decimalYear()) / span;
		return a.deltaT() + t * (b.deltaT() - a.deltaT());
	}


	/**
	 * Parses the IERS monthly file. Each data line holds the year, month,
	 * day and ΔT in seconds, separated by whitespace. Lines starting with
	 * {@code #} or {@code %} are ignored, as are blank lines.
	 *
	 * <p>The parser strips an optional UTF-8 byte-order mark (U+FEFF) that
	 * some editors prepend to the file. Without stripping it, the BOM would
	 * glue itself to the first character of the first line and the comment
	 * check {@code startsWith("#")} would fail, silently discarding the
	 * entire file.</p>
	 *
	 * <p>Each data line is split on one or more whitespace characters; the
	 * first four tokens must be the year, month, day and ΔT. Any trailing
	 * tokens are ignored, so the parser is forward-compatible with future
	 * revisions of the file that add extra columns.</p>
	 */
	private static List<IersSample> parseIERSFile(final InputStream in) throws IOException{
		final List<IersSample> out = new ArrayList<>();
		try(final BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))){
			String line;
			boolean firstLine = true;
			while((line = reader.readLine()) != null){
				// Strip the UTF-8 BOM, if present, from the very first line.
				if(firstLine){
					line = stripBom(line);

					firstLine = false;
				}

				final String trimmed = line.trim();
				if(trimmed.isEmpty()
						|| trimmed.startsWith("#")
						|| trimmed.startsWith("%")
						|| trimmed.startsWith("!"))
					continue;

				final String[] tokens = StringUtils.split(trimmed);
				if(tokens.length < 4){
					if(Character.isDigit(trimmed.charAt(0)))
						throw new IOException("Truncated Delta T row '" + trimmed + "'");
					continue;
				}

				try{
					final int year = Integer.parseInt(tokens[0]);
					final int month = Integer.parseInt(tokens[1]);
					final int day = Integer.parseInt(tokens[2]);
					final double dt = Double.parseDouble(tokens[3]);

					//the same convention of the queries (a mean Julian year of 365.25 days from J2000.0)
					final double decimalYear = jdToDecimalYear(JulianDate.ofHistorical(year, month, day));
					if(!out.isEmpty() && decimalYear <= out.getLast().decimalYear())
						throw new IOException("Delta T row '" + trimmed + "' is not after the previous one");
					out.add(new IersSample(decimalYear, dt));
				}
				catch(final IllegalArgumentException iae){
					// a line that starts like a data row but does not parse: the file is corrupted, not a header
					throw new IOException("Malformed Delta T row '" + trimmed + "'", iae);
				}
			}
		}
		return out;
	}

	/**
	 * Removes a leading UTF-8 byte-order mark (U+FEFF) from a string. The
	 * BOM appears in a Java string as a single {@code char} at position
	 * zero, so it can be checked with a direct comparison.
	 */
	private static String stripBom(final String s){
		return (!s.isEmpty() && s.charAt(0) == '\uFEFF'? s.substring(1): s);
	}


	/* ======================================================================
	 *                          Spline evaluation
	 * ====================================================================== */

	/**
	 * Evaluates the S/M/H spline at the given decimal year. Outside the
	 * table, the first or last interval is used as a constant extension,
	 * which is what the blend expects near the boundary.
	 */
	private static double splineValue(final double y){
		final double yc = Math.clamp(y, SPLINE_START, SPLINE_END - 1.e-9);

		int lo = 0;
		int hi = SPLINE_ROWS.size() - 1;
		while(hi - lo > 1){
			final int mid = (lo + hi) >>> 1;
			if(SPLINE_ROWS.get(mid).kStart() <= yc)
				lo = mid;
			else
				hi = mid;
		}

		final SplineRow row = SPLINE_ROWS.get(lo);
		final double span = row.kEnd() - row.kStart();
		final double t = (span > 0.? (yc - row.kStart()) / span: 0.);
		return row.a0() + t * (row.a1() + t * (row.a2() + t * row.a3()));
	}


	/**
	 * Parses the S/M/H spline table. The file is fixed-format but the
	 * tokens are whitespace-separated, so a simple splitter works. Header
	 * lines (starting with {@code -} or text) are skipped automatically
	 * because their tokens do not parse as numbers.
	 */
	private static List<SplineRow> parseSplineFile(final InputStream in) throws IOException{
		final List<SplineRow> out = new ArrayList<>();
		try(BufferedReader reader = new BufferedReader(
			new InputStreamReader(in, StandardCharsets.UTF_8))){
			String line;
			while((line = reader.readLine()) != null){
				final String trimmed = line.trim();
				if(trimmed.isEmpty() || trimmed.startsWith("-")
					|| trimmed.startsWith("#") || trimmed.startsWith("%"))
					continue;

				final String[] tokens = StringUtils.split(trimmed);
				if(tokens.length < 7){
					if(Character.isDigit(trimmed.charAt(0)))
						throw new IOException("Truncated Delta T spline row '" + trimmed + "'");
					continue;
				}

				try{
					// tokens[0] is the row index; skip it.
					final double kStart = Double.parseDouble(tokens[1]);
					final double kEnd = Double.parseDouble(tokens[2]);
					final double a0 = Double.parseDouble(tokens[3]);
					final double a1 = Double.parseDouble(tokens[4]);
					final double a2 = Double.parseDouble(tokens[5]);
					final double a3 = Double.parseDouble(tokens[6]);
					out.add(new SplineRow(kStart, kEnd, a0, a1, a2, a3));
				}
				catch(final NumberFormatException nfe){
					// the header lines are text; a row that starts with a number but does not parse is a corrupted file
					if(Character.isDigit(trimmed.charAt(0)))
						throw new IOException("Malformed Delta T spline row '" + trimmed + "'", nfe);
				}
			}
		}
		return out;
	}


	/* ======================================================================
	 *                          Corrected values
	 * ====================================================================== */

	/**
	 * S/M/H spline value with the secular-acceleration correction that
	 * brings it onto the ELP/MPP02 convention (from the −25.85″/cy² the spline was computed with).
	 */
	private static double splineValueCorrected(final double y){
		return splineValue(y) + secularAccelerationCorrection(y, SPLINE_TIDAL_ACCELERATION);
	}

	/**
	 * Espenak-Meeus polynomial with the secular-acceleration correction
	 * that brings it onto the ELP/MPP02 convention.
	 */
	private static double polynomialValueCorrected(final double y){
		return polynomialDeltaT(y) + secularAccelerationCorrection(y, POLYNOMIAL_TIDAL_ACCELERATION);
	}

	/**
	 * Extrapolation after the last IERS observation: the Espenak-Meeus polynomial, shifted so that it starts from the
	 * last observed value (the polynomial of 2005-2050 is out of date: it would be about 6 s above it already now). The shift
	 * fades out linearly over {@link #EXTRAPOLATION_FADE_YEARS} years.
	 */
	// Note: the USNO table (deltat.data) does not tell the observed rows from the predicted ones (the last ones, a few months at
	// most, differ from the separate predictions file by about 0.1 s): the anchor is its last row, and the fade hides the rest.
	private static double anchoredExtrapolation(final double y){
		final double weight = Math.max(0., 1. - (y - IERS_END) / EXTRAPOLATION_FADE_YEARS);
		return polynomialValueCorrected(y) + AnchorOffset.VALUE * weight;
	}

	/**
	 * The shift between the last IERS value and the polynomial at the same instant: a constant, computed once on first use
	 * (not in the static initializer of the class, that runs before the coefficients of the polynomials are set).
	 */
	private static final class AnchorOffset{
		private static final double VALUE = iersValue(IERS_END) - polynomialValueCorrected(IERS_END);
	}


	/* ======================================================================
	 *                          Espenak-Meeus polynomials
	 * ====================================================================== */

	//coefficients of the Espenak-Meeus polynomials, in the order of the intervals of polynomialDeltaT
	private static final double[] POLY_0 = {
		10583.6, -1014.41, 33.78311, -5.952053,
		-0.1798452, 0.022174192, 0.0090316521};
	private static final double[] POLY_1 = {
		1574.2, -556.01, 71.23472, 0.319781,
		-0.8503463, -0.005050998, 0.0083572073};
	private static final double[] POLY_2 = {
		120., -0.9808, -0.01532, 1. / 7129.};
	private static final double[] POLY_3 = {
		8.83, 0.1603, -0.0059285, 0.00013336, -1. / 1174000.};
	private static final double[] POLY_4 = {
		13.72, -0.332447, 0.0068612, 0.0041116,
		-0.00037436, 0.0000121272, -0.0000001699, 0.000000000875};
	private static final double[] POLY_5 = {
		7.62, 0.5737, -0.251754, 0.01680668,
		-0.0004473624, 1. / 233174.};
	private static final double[] POLY_6 = {
		-2.79, 1.494119, -0.0598939, 0.0061966, -0.000197};
	private static final double[] POLY_7 = {
		21.20, 0.84493, -0.076100, 0.0020936};
	private static final double[] POLY_8 = {
		29.07, 0.407, -1. / 233., 1. / 2547.};
	private static final double[] POLY_9 = {
		45.45, 1.067, -1. / 260., -1. / 718.};
	private static final double[] POLY_10 = {
		63.86, 0.3345, -0.060374, 0.0017275,
		0.000651814, 0.00002373599};
	private static final double[] POLY_11 = {
		62.92, 0.32217, 0.005589};

	/**
	 * Evaluates the Espenak-Meeus piecewise polynomial for ΔT. The return
	 * value is in seconds and assumes the Morrison-Stephenson lunar
	 * secular acceleration of −26″/cy². The caller must add
	 * {@link #secularAccelerationCorrection(double)} to bring it onto the
	 * ELP/MPP02 convention of −25.858″/cy².
	 */
	private static double polynomialDeltaT(final double y){
		if(y < -500.)
			return -20. + 32. * sq((y - 1820.) / 100.);

		if(y < 500.)
			return MathHelper.polynomial(y / 100., POLY_0);

		if(y < 1600.)
			return MathHelper.polynomial((y - 1000.) / 100., POLY_1);

		if(y < 1700.)
			return MathHelper.polynomial(y - 1600., POLY_2);

		if(y < 1800.)
			return MathHelper.polynomial(y - 1700., POLY_3);

		if(y < 1860.)
			return MathHelper.polynomial(y - 1800., POLY_4);

		if(y < 1900.)
			return MathHelper.polynomial(y - 1860., POLY_5);

		if(y < 1920.)
			return MathHelper.polynomial(y - 1900., POLY_6);

		if(y < 1941.)
			return MathHelper.polynomial(y - 1920., POLY_7);

		if(y < 1961.)
			return MathHelper.polynomial(y - 1950., POLY_8);

		if(y < 1986.)
			return MathHelper.polynomial(y - 1975., POLY_9);

		if(y < 2005.)
			return MathHelper.polynomial(y - 2000., POLY_10);

		if(y < 2050.)
			return MathHelper.polynomial(y - 2000., POLY_11);

		if(y < 2150.)
			return -20. + 32. * sq((y - 1820.) / 100.) - 0.5628 * (2150. - y);

		return -20. + 32. * sq((y - 1820.) / 100.);
	}


	/**
	 * Correction for the difference in the adopted lunar secular
	 * acceleration: {@code −0.91072·(n_ELP − n_source)·u²} seconds, with {@code u = (y − 1955)/100}. The
	 * Espenak-Meeus polynomials assume −26″/cy²; the S/M/H spline was computed with the lunar laser ranging
	 * value (−25.85″/cy², as in the DE430 ephemeris, the one of the HMNAO table); ELP/MPP02 uses −25.858″/cy².
	 * The correction is quadratic around 1955 (below 0.04 s within 2005).
	 *
	 * @param y      the decimal year
	 * @param source the tidal acceleration the source assumes [″/cy²]
	 */
	private static double secularAccelerationCorrection(final double y, final double source){
		return -0.91072 * (ELP_TIDAL_ACCELERATION - source) * sq((y - 1955.) / 100.);
	}


	/* ======================================================================
	 *                          Helpers
	 * ====================================================================== */

	private static double sq(final double x){
		return x * x;
	}

	/**
	 * Converts a Julian Day Number at 0h UT to a decimal year. Uses the
	 * standard J2000 epoch and a mean Julian year of 365.25 days; the
	 * error is below one day for the range of interest.
	 */
	private static double jdToDecimalYear(final double jd){
		return 2000. + JulianDate.centuryJ2000Of(jd) * 100.;
	}

}
