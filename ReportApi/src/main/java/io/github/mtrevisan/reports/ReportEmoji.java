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

import java.util.Map;


/** The emoji that a text can write with a code between colons ({@code :smile:}). */
public final class ReportEmoji{

	private static final int MAX_CODE = 24;
	private static final Map<String, String> EMOJI = Map.ofEntries(
		Map.entry("smile", "😄"), Map.entry("grin", "😁"), Map.entry("joy", "😂"), Map.entry("wink", "😉"),
		Map.entry("heart", "❤"), Map.entry("+1", "👍"), Map.entry("-1", "👎"), Map.entry("tada", "🎉"),
		Map.entry("warning", "⚠"), Map.entry("white_check_mark", "✅"), Map.entry("heavy_check_mark", "✔"), Map.entry("x", "❌"),
		Map.entry("star", "⭐"), Map.entry("fire", "🔥"), Map.entry("eyes", "👀"), Map.entry("thinking", "🤔"),
		Map.entry("wave", "👋"), Map.entry("pray", "🙏"), Map.entry("clap", "👏"), Map.entry("rocket", "🚀"),
		Map.entry("book", "📖"), Map.entry("books", "📚"), Map.entry("memo", "📝"), Map.entry("pushpin", "📌"),
		Map.entry("link", "🔗"), Map.entry("bulb", "💡"), Map.entry("question", "❓"), Map.entry("exclamation", "❗"),
		Map.entry("cross", "✝"), Map.entry("church", "⛪"), Map.entry("house", "🏠"), Map.entry("tree", "🌳"),
		Map.entry("ring", "💍"), Map.entry("baby", "👶"), Map.entry("family", "👪"), Map.entry("skull", "💀"),
		Map.entry("globe_with_meridians", "🌐"), Map.entry("earth_europe", "🌍"), Map.entry("hourglass", "⌛"),
		Map.entry("scroll", "📜"), Map.entry("mag", "🔍"), Map.entry("lock", "🔒"), Map.entry("key", "🔑"));


	private ReportEmoji(){}


	/** @return	The emoji of a code ({@code smile} for {@code :smile:}), {@code null} if there is none. */
	public static String of(final String code){
		return EMOJI.get(code);
	}

	/**
	 * @param text	A text (can be {@code null}).
	 * @return	The text with the codes of the emoji it has ({@code :smile:}) written as the emoji; a code that is not known, and the colons of a time
	 * 	({@code 12:30:45}), are left as they are.
	 */
	public static String replaceCodes(final String text){
		if(text == null || text.indexOf(':') < 0)
			return text;

		final StringBuilder sb = new StringBuilder(text.length());
		int i = 0;
		while(i < text.length()){
			final char c = text.charAt(i);
			if(c == ':'){
				final int end = text.indexOf(':', i + 1);
				if(end > i + 1 && end - i <= MAX_CODE){
					final String emoji = EMOJI.get(text.substring(i + 1, end));
					if(emoji != null){
						sb.append(emoji);
						i = end + 1;
						continue;
					}
				}
			}
			sb.append(c);
			i ++;
		}
		return sb.toString();
	}

}
