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
package io.github.mtrevisan.familylegacy.util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;


/**
 * A small JSON reader and writer, for the few places that keep a structured value in a text (a saved search): the application has no JSON
 * library, and does not need one for this.
 * <p>
 * A value is read as a {@code Map<String, Object>} (in the order of the text), a {@code List<Object>}, a {@code String}, a {@code Long} (a number
 * without fraction or exponent), a {@code Double}, a {@code Boolean} or {@code null}; the writer accepts the same, and {@code Integer} too.
 * The reader is strict: what is not JSON, or has something after the value, is an {@link IllegalArgumentException} that says where.
 */
public final class MiniJson{

	private static final int MAX_DEPTH = 64;
	private static final Pattern NUMBER = Pattern.compile("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?");


	private final String text;
	private int position;


	private MiniJson(final String text){
		this.text = text;
	}


	/**
	 * @param json	A JSON text.
	 * @return	The value it holds (see the class).
	 * @throws IllegalArgumentException	If the text is not JSON.
	 */
	public static Object parse(final String json){
		if(json == null)
			throw new IllegalArgumentException("No JSON text");

		final MiniJson reader = new MiniJson(json);
		final Object value = reader.readValue(0);
		reader.skipBlanks();
		if(reader.position < json.length())
			throw reader.error("something after the value");
		return value;
	}

	/**
	 * @param value	A value (see the class).
	 * @return	The JSON text of the value, on one line.
	 * @throws IllegalArgumentException	If the value has something else in it.
	 */
	public static String write(final Object value){
		final StringBuilder out = new StringBuilder();
		write(value, out, 0);
		return out.toString();
	}


	private static void write(final Object value, final StringBuilder out, final int depth){
		//the same limit as the reader: a structure that contains itself would overflow the stack
		if(depth > MAX_DEPTH)
			throw new IllegalArgumentException("Too deeply nested (a structure that contains itself?)");

		switch(value){
			case null -> out.append("null");
			case String string -> writeString(string, out);
			case Boolean bool -> out.append(bool);
			case Long number -> out.append(number);
			case Integer number -> out.append(number);
			case Double number -> {
				if(number.isNaN() || number.isInfinite())
					throw new IllegalArgumentException("Not a JSON number: " + number);

				out.append(number);
			}
			case Map<?, ?> map -> {
				out.append('{');
				boolean first = true;
				for(final Map.Entry<?, ?> entry : map.entrySet()){
					if(!(entry.getKey() instanceof String key))
						throw new IllegalArgumentException("A key of an object is not a text: " + entry.getKey());

					if(!first)
						out.append(',');
					first = false;
					writeString(key, out);
					out.append(':');
					write(entry.getValue(), out, depth + 1);
				}
				out.append('}');
			}
			case List<?> list -> {
				out.append('[');
				for(int i = 0; i < list.size(); i ++){
					if(i > 0)
						out.append(',');
					write(list.get(i), out, depth + 1);
				}
				out.append(']');
			}
			default -> throw new IllegalArgumentException("Not a JSON value: " + value.getClass().getName());
		}
	}

	private static void writeString(final String string, final StringBuilder out){
		out.append('"');
		for(int i = 0; i < string.length(); i ++){
			final char c = string.charAt(i);
			switch(c){
				case '"' -> out.append("\\\"");
				case '\\' -> out.append("\\\\");
				case '\n' -> out.append("\\n");
				case '\r' -> out.append("\\r");
				case '\t' -> out.append("\\t");
				default -> {
					if(c < 0x20)
						out.append(String.format(java.util.Locale.ROOT, "\\u%04x", (int)c));
					else
						out.append(c);
				}
			}
		}
		out.append('"');
	}


	private Object readValue(final int depth){
		if(depth > MAX_DEPTH)
			throw error("too deep");

		skipBlanks();
		if(position >= text.length())
			throw error("a value was expected");

		final char c = text.charAt(position);
		return switch(c){
			case '{' -> readObject(depth);
			case '[' -> readArray(depth);
			case '"' -> readString();
			case 't' -> readWord("true", Boolean.TRUE);
			case 'f' -> readWord("false", Boolean.FALSE);
			case 'n' -> readWord("null", null);
			default -> {
				if(c == '-' || (c >= '0' && c <= '9'))
					yield readNumber();
				throw error("unexpected '" + c + "'");
			}
		};
	}

	private Map<String, Object> readObject(final int depth){
		final Map<String, Object> map = new LinkedHashMap<>();
		position ++;
		skipBlanks();
		if(peek() == '}'){
			position ++;
			return map;
		}

		while(true){
			skipBlanks();
			if(peek() != '"')
				throw error("a key was expected");

			final String key = readString();
			skipBlanks();
			expect(':');
			map.put(key, readValue(depth + 1));
			skipBlanks();
			final char next = peek();
			position ++;
			if(next == '}')
				return map;
			if(next != ',')
				throw error("',' or '}' was expected");
		}
	}

	private List<Object> readArray(final int depth){
		final List<Object> list = new ArrayList<>();
		position ++;
		skipBlanks();
		if(peek() == ']'){
			position ++;
			return list;
		}

		while(true){
			list.add(readValue(depth + 1));
			skipBlanks();
			final char next = peek();
			position ++;
			if(next == ']')
				return list;
			if(next != ',')
				throw error("',' or ']' was expected");
		}
	}

	private String readString(){
		final StringBuilder sb = new StringBuilder();
		position ++;
		while(true){
			if(position >= text.length())
				throw error("a text is not closed");

			final char c = text.charAt(position ++);
			if(c == '"')
				return sb.toString();
			if(c < 0x20)
				throw error("a control character in a text");
			if(c != '\\'){
				sb.append(c);
				continue;
			}

			if(position >= text.length())
				throw error("a text is not closed");
			final char escaped = text.charAt(position ++);
			switch(escaped){
				case '"', '\\', '/' -> sb.append(escaped);
				case 'b' -> sb.append('\b');
				case 'f' -> sb.append('\f');
				case 'n' -> sb.append('\n');
				case 'r' -> sb.append('\r');
				case 't' -> sb.append('\t');
				case 'u' -> {
					if(position + 4 > text.length())
						throw error("a \\u escape is not complete");

					//(Integer.parseInt would take a sign too)
					int code = 0;
					for(int i = 0; i < 4; i ++){
						final int digit = Character.digit(text.charAt(position + i), 16);
						if(digit < 0)
							throw error("a \\u escape is not hexadecimal");

						code = (code << 4) | digit;
					}
					sb.append((char)code);
					position += 4;
				}
				default -> throw error("unknown escape \\" + escaped);
			}
		}
	}

	private Object readNumber(){
		final int start = position;
		boolean fraction = false;
		if(peek() == '-')
			position ++;
		while(position < text.length()){
			final char c = text.charAt(position);
			if(c >= '0' && c <= '9')
				position ++;
			else if(c == '.' || c == 'e' || c == 'E' || c == '+' || c == '-'){
				fraction = true;
				position ++;
			}
			else
				break;
		}

		final String number = text.substring(start, position);
		//the grammar of JSON: no leading zeros, digits on both sides of a point, digits in an exponent
		if(!NUMBER.matcher(number).matches()){
			position = start;
			throw error("not a number: " + number);
		}
		try{
			return (fraction? (Object)Double.valueOf(number): (Object)Long.valueOf(number));
		}
		catch(final NumberFormatException e){
			position = start;
			throw error("not a number: " + number);
		}
	}

	private Object readWord(final String word, final Object value){
		if(!text.startsWith(word, position))
			throw error("unexpected text");

		position += word.length();
		return value;
	}

	private void skipBlanks(){
		while(position < text.length() && Character.isWhitespace(text.charAt(position)))
			position ++;
	}

	private char peek(){
		if(position >= text.length())
			throw error("the text ends too soon");

		return text.charAt(position);
	}

	private void expect(final char c){
		if(peek() != c)
			throw error("'" + c + "' was expected");

		position ++;
	}

	private IllegalArgumentException error(final String message){
		return new IllegalArgumentException("Not JSON at " + position + ": " + message);
	}

}
