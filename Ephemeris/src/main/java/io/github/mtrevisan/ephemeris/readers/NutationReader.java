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
package io.github.mtrevisan.ephemeris.readers;

import io.github.mtrevisan.ephemeris.helpers.JulianDate;
import org.apache.commons.lang3.StringUtils;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;


public final class NutationReader{

	/**
	 * @param j         0 = constant term, 1 = linear term with time
	 * @param arguments l, l', F, D, Om, L_Me, L_Ve, L_E, L_Ma, L_J, L_Sa, L_U, L_Ne, p_A
	 * @param bSin      B"_i (sin component)
	 * @param bCos      B_i (cos component)
	 */
	public record NutationTerm(int j, int[] arguments, double bSin, double bCos){
			private static final double UAS_TO_RAD = StrictMath.PI / (180. * JulianDate.SECONDS_PER_HOUR * 1_000_000.);

			public NutationTerm(final int j, final int[] arguments, final double bSin, final double bCos){
				this.j = j;
				this.arguments = arguments;

				// Convert microarcseconds (uas) to radians
				this.bSin = bSin * UAS_TO_RAD;
				this.bCos = bCos * UAS_TO_RAD;
			}

	}


	private NutationReader(){}


	private static InputStream openResource(final ClassLoader classLoader, final String filename){
		final InputStream is = classLoader.getResourceAsStream(filename);
		if(is == null)
			throw new IllegalArgumentException("Nutation file not found: " + filename);

		return is;
	}

	public static List<NutationTerm> readIau2000a(final String filename) throws IOException{
		final ClassLoader classLoader = NutationReader.class.getClassLoader();
		final List<NutationTerm> terms = new ArrayList<>();
		try(final InputStream is = openResource(classLoader, filename);
			 final InputStreamReader sr = new InputStreamReader(is, StandardCharsets.UTF_8);
			 final BufferedReader reader = new BufferedReader(sr)){

			String line;
			int currentJ = 0; // Default to j=0 until specified
			int expected = -1;
			int found = 0;
			while((line = reader.readLine()) != null){
				line = line.trim();

				// Detect section headers for j = 0 or j = 1
				if(line.startsWith("j =")){
					checkCount(filename, expected, found);
					expected = (StringUtils.normalizeSpace(line).contains("Number of terms =")? Integer.parseInt(StringUtils.substringAfterLast(line, "=").trim()): -1);
					found = 0;
					if(line.contains("j = 0"))
						currentJ = 0;
					else if(line.contains("j = 1"))
						currentJ = 1;

					continue;
				}

				// Skip comments, headers, dashes, and empty lines: a term starts with its index
				if(line.isEmpty() || !Character.isDigit(line.charAt(0)))
					continue;

				final String[] parts = StringUtils.split(line);
				if(parts.length < 17)
					throw new IOException("Truncated term in " + filename + ": " + line);

				try{
					final double bSin = Double.parseDouble(parts[1]);
					final double bCos = Double.parseDouble(parts[2]);

					final int[] arguments = new int[14];
					for(int i = 0; i < 14; i ++)
						arguments[i] = Integer.parseInt(parts[3 + i]);

					terms.add(new NutationTerm(currentJ, arguments, bSin, bCos));
					found ++;
				}
				catch(final NumberFormatException nfe){
					throw new IOException("Malformed term in " + filename + ": " + line, nfe);
				}
			}
			checkCount(filename, expected, found);
		}
		return terms;
	}

	/** A section that declares its number of terms must have exactly that many: a truncated file would give a wrong nutation. */
	private static void checkCount(final String filename, final int expected, final int found) throws IOException{
		if(expected >= 0 && expected != found)
			throw new IOException("Truncated " + filename + ": expected " + expected + " terms, found " + found);
	}

}
