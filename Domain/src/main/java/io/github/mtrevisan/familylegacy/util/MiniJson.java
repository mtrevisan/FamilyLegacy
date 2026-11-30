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


/**
 * A small JSON reader and writer for the structures of the application (a saved search, the arguments of a tool): objects, arrays,
 * strings, numbers, booleans and {@code null}, no more. It reads into {@link Map} (in the order written), {@link List}, {@link String},
 * {@link Long} or {@link Double}, {@link Boolean} and {@code null}, and writes the same.
 * <p>
 * It exists to avoid a library for a few dozen lines, and is not meant for big documents.
 * </p>
 */
public final class MiniJson{

	private static final int MAX_DEPTH = 64;


	private final String text;
	private int position;


	private MiniJson(final String text){
		this.text = text;
	}


	/**
	 * @param value	A {@link Map} with {@link String} keys, a {@link List}, a {@link CharSequence}, a {@link Number}, a {@link Boolean} or
	 * 	{@code null}, nested as needed.
	 * @return	The JSON text, compact.
	 * @throws IllegalArgumentException	If the value holds anything else.
	 */
	public static String write(final Object value){
		final StringBuilder out = new StringBuilder();
		write(value, out);
		return out.toString();
	}

	private static void write(final Object value, final StringBuilder out){
		if(value == null)
			out.append("null");
		else if(value instanceof CharSequence sequence)
			writeString(sequence.toString(), out);
		else if(value instanceof Boolean || value instanceof Long || value instanceof Integer || value instanceof Short
				|| value instanceof Byte)
			out.append(value);
		else if(value instanceof Number number){
			final double d = number.doubleValue();
			if(Double.isNaN(d) || Double.isInfinite(d))
				throw new IllegalArgumentException("Not a JSON number: " + d);
			out.append(d == Math.rint(d) && Math.abs(d) < 1e15? Long.toString((long)d): Double.toString(d));
		}
		else if(value instanceof Map<?, ?> map){
			out.append('{');
			boolean first = true;
			for(final Map.Entry<?, ?> entry : map.entrySet()){
				if(!(entry.getKey() instanceof String key))
					throw new IllegalArgumentException("A JSON key must be a string: " + entry.getKey());

				if(!first)
					out.append(',');
				first = false;
				writeString(key, out);
				out.append(':');
				write(entry.getValue(), out);
			}
			out.append('}');
		}
		else if(value instanceof Iterable<?> list){
			out.append('[');
			boolean first = true;
			for(final Object item : list){
				if(!first)
					out.append(',');
				first = false;
				write(item, out);
			}
			out.append(']');
		}
		else
			throw new IllegalArgumentException("Not a JSON value: " + value.getClass().getName());
	}

	private static void writeString(final String value, final StringBuilder out){
		out.append('"');
		for(int i = 0, length = value.length(); i < length; i ++){
			final char c = value.charAt(i);
			switch(c){
				case '"' -> out.append("\\\"");
				case '\\' -> out.append("\\\\");
				case '\n' -> out.append("\\n");
				case '\r' -> out.append("\\r");
				case '\t' -> out.append("\\t");
				default -> {
					if(c < 0x20)
						out.append(String.format("\\u%04x", (int)c));
					else
						out.append(c);
				}
			}
		}
		out.append('"');
	}


	/**
	 * @param json	A JSON text.
	 * @return	The value it holds, see the class description.
	 * @throws IllegalArgumentException	If the text is not valid JSON.
	 */
	public static Object parse(final String json){
		if(json == null)
			throw new IllegalArgumentException("No JSON text");

		final MiniJson reader = new MiniJson(json);
		final Object value = reader.readValue(0);
		reader.skipSpaces();
		if(reader.position < json.length())
			throw reader.error("unexpected text after the value");
		return value;
	}

	/** @return	The object the text holds, with its keys in the order written. */
	@SuppressWarnings("unchecked")
	public static Map<String, Object> parseObject(final String json){
		if(!(parse(json) instanceof Map<?, ?> map))
			throw new IllegalArgumentException("Not a JSON object");
		return (Map<String, Object>)map;
	}


	private Object readValue(final int depth){
		if(depth > MAX_DEPTH)
			throw error("too deeply nested");

		skipSpaces();
		if(position >= text.length())
			throw error("unexpected end");

		final char c = text.charAt(position);
		return switch(c){
			case '{' -> readObject(depth);
			case '[' -> readArray(depth);
			case '"' -> readString();
			case 't' -> readWord("true", Boolean.TRUE);
			case 'f' -> readWord("false", Boolean.FALSE);
			case 'n' -> readWord("null", null);
			default -> readNumber();
		};
	}

	private Map<String, Object> readObject(final int depth){
		final Map<String, Object> map = new LinkedHashMap<>();
		position ++;
		skipSpaces();
		if(peek() == '}'){
			position ++;
			return map;
		}

		while(true){
			skipSpaces();
			if(peek() != '"')
				throw error("a key was expected");
			final String key = readString();
			skipSpaces();
			expect(':');
			map.put(key, readValue(depth + 1));
			skipSpaces();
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
		skipSpaces();
		if(peek() == ']'){
			position ++;
			return list;
		}

		while(true){
			list.add(readValue(depth + 1));
			skipSpaces();
			final char next = peek();
			position ++;
			if(next == ']')
				return list;
			if(next != ',')
				throw error("',' or ']' was expected");
		}
	}

	private String readString(){
		position ++;
		final StringBuilder out = new StringBuilder();
		while(position < text.length()){
			final char c = text.charAt(position ++);
			if(c == '"')
				return out.toString();
			if(c != '\\'){
				out.append(c);
				continue;
			}

			if(position >= text.length())
				break;
			final char escaped = text.charAt(position ++);
			switch(escaped){
				case '"', '\\', '/' -> out.append(escaped);
				case 'n' -> out.append('\n');
				case 'r' -> out.append('\r');
				case 't' -> out.append('\t');
				case 'b' -> out.append('\b');
				case 'f' -> out.append('\f');
				case 'u' -> {
					if(position + 4 > text.length())
						throw error("a truncated \\u escape");
					try{
						out.append((char)Integer.parseInt(text.substring(position, position + 4), 16));
					}
					catch(final NumberFormatException e){
						throw error("a bad \\u escape");
					}
					position += 4;
				}
				default -> throw error("a bad escape");
			}
		}
		throw error("an unterminated string");
	}

	private Object readWord(final String word, final Object value){
		if(!text.startsWith(word, position))
			throw error("unexpected text");

		position += word.length();
		return value;
	}

	private Object readNumber(){
		final int start = position;
		boolean decimal = false;
		while(position < text.length()){
			final char c = text.charAt(position);
			if(c == '.' || c == 'e' || c == 'E')
				decimal = true;
			else if(!(c >= '0' && c <= '9') && c != '-' && c != '+')
				break;
			position ++;
		}
		final String number = text.substring(start, position);
		try{
			return (decimal? (Object)Double.valueOf(number): (Object)Long.valueOf(number));
		}
		catch(final NumberFormatException e){
			position = start;
			throw error("a value was expected");
		}
	}

	private void skipSpaces(){
		while(position < text.length() && Character.isWhitespace(text.charAt(position)))
			position ++;
	}

	private char peek(){
		if(position >= text.length())
			throw error("unexpected end");
		return text.charAt(position);
	}

	private void expect(final char c){
		if(peek() != c)
			throw error("'" + c + "' was expected");
		position ++;
	}

	private IllegalArgumentException error(final String message){
		return new IllegalArgumentException("Not valid JSON (" + message + ") at position " + position);
	}

}
