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
package io.github.mtrevisan.reports;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


/**
 * The check on the SVG images that a report copies into a page, a book or a website: an SVG is a document that can carry scripts, handlers of
 * events, foreign content and references to the network, all of which would run (or phone home) when the file is opened by itself in a browser
 * or a reader.
 * <p>
 * The check is a rejection, not a cleaning: an SVG with any of the following is not safe, and the renderer leaves it out.
 * </p>
 * <ul>
 * 	<li>{@code <script}, {@code <foreignObject}, {@code <iframe}, {@code <embed}, {@code <object}, the animation elements ({@code <animate},
 * 	{@code <set}: they can rewrite an {@code href}), an entity declaration;</li>
 * 	<li>a {@code javascript:} or {@code vbscript:} address, or a {@code data:} address that is not an image;</li>
 * 	<li>an attribute that is a handler of events ({@code onload=}, {@code onclick=}, ...);</li>
 * 	<li>a reference to something that is not in the file: an {@code href}/{@code src} that is not a fragment ({@code #id}) or an image in a
 * 	{@code data:} address, a {@code url(...)} or an {@code @import} to an address.</li>
 * </ul>
 * <p>
 * The text is looked at after the numeric character references are decoded ({@code &#106;avascript:}), and in lower case.
 * </p>
 */
public final class ReportSvg{

	/** The largest SVG that is examined (and so accepted): a bigger one is not an illustration. */
	private static final int MAX_BYTES = 8 * 1024 * 1024;

	private static final Pattern CHARACTER_REFERENCE = Pattern.compile("&#(?:x([0-9a-f]{1,6})|([0-9]{1,7}));?");
	private static final Pattern EVENT_HANDLER = Pattern.compile("[\\s\"'/]on[a-z]+\\s*=");
	/** An {@code href} or {@code src} attribute whose value is not a fragment of the same file. */
	private static final Pattern EXTERNAL_REFERENCE = Pattern.compile("(?:href|src)\\s*=\\s*[\"']?\\s*(?!#)(?!data:image/)[^\"'\\s>]");
	private static final Pattern EXTERNAL_URL = Pattern.compile("url\\(\\s*[\"']?\\s*(?!#)(?!data:image/)[^\"'\\s)#]");
	private static final String[] FORBIDDEN = {"<script", "<foreignobject", "<iframe", "<embed", "<object", "<!entity", "javascript:",
		"vbscript:", "@import", "<animate"};
	/** The element {@code set} (that can rewrite an {@code href}), with or without a prefix: not a name that only starts with it ({@code <settings}). */
	private static final Pattern SET_ELEMENT = Pattern.compile("<(?:[a-z][a-z0-9]*:)?set(?=[\\s/>])");


	private ReportSvg(){}


	/**
	 * @param svg	The text of an SVG (can be {@code null}).
	 * @return	Whether the SVG has nothing that runs or reaches the network.
	 */
	public static boolean isSafe(final String svg){
		if(svg == null)
			return false;

		final String text = decodeCharacterReferences(svg).toLowerCase(Locale.ROOT);
		for(final String forbidden : FORBIDDEN)
			if(text.contains(forbidden))
				return false;
		return !SET_ELEMENT.matcher(text).find()
			&& !EVENT_HANDLER.matcher(text).find()
			&& !EXTERNAL_REFERENCE.matcher(text).find()
			&& !EXTERNAL_URL.matcher(text).find();
	}

	/**
	 * @param file	The SVG file.
	 * @return	Whether the file can be read, is not too big, is not in a UTF-16 encoding (that is not examined) and {@link #isSafe(String)} accepts it.
	 */
	public static boolean isSafe(final Path file){
		try(final InputStream in = Files.newInputStream(file)){
			final byte[] bytes = in.readNBytes(MAX_BYTES + 1);
			if(bytes.length > MAX_BYTES)
				return false;
			if(bytes.length >= 2 && ((bytes[0] == (byte)0xFE && bytes[1] == (byte)0xFF) || (bytes[0] == (byte)0xFF && bytes[1] == (byte)0xFE)))
				return false;

			return isSafe(new String(bytes, StandardCharsets.ISO_8859_1));
		}
		catch(final IOException ignored){
			return false;
		}
	}

	private static String decodeCharacterReferences(final String text){
		if(text.indexOf("&#") < 0)
			return text;

		final Matcher matcher = CHARACTER_REFERENCE.matcher(text);
		final StringBuilder sb = new StringBuilder(text.length());
		while(matcher.find()){
			final String hexadecimal = matcher.group(1);
			final int codePoint;
			try{
				codePoint = (hexadecimal != null? Integer.parseInt(hexadecimal, 16): Integer.parseInt(matcher.group(2)));
			}
			catch(final NumberFormatException ignored){
				matcher.appendReplacement(sb, "");
				continue;
			}
			matcher.appendReplacement(sb, Matcher.quoteReplacement(Character.isValidCodePoint(codePoint)
				? new String(Character.toChars(codePoint))
				: ""));
		}
		matcher.appendTail(sb);
		return sb.toString();
	}

}
