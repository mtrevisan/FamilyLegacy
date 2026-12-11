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
package io.github.mtrevisan.familylegacy.importer.gedcom;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CoderResult;
import java.nio.charset.CodingErrorAction;


/**
 * A buffered reader that knows how many byte sequences could not be decoded (each of them is read as the replacement character,
 * U+FFFD): a replacement character that is in the file is not counted.
 */
public class GEDCOMBufferedReader extends BufferedReader{

	private static final int BUFFER_SIZE = 8192;

	private final DecodingReader decoding;
	/** The reader of ANSEL, that counts the bytes it cannot decode, {@code null} for the others. */
	private final AnselInputStreamReader ansel;


	/** Reads the stream with the given charset, counting the invalid sequences. */
	public GEDCOMBufferedReader(final InputStream in, final Charset charset){
		this(new DecodingReader(in, charset));
	}

	/** Reads the characters of a reader that does not report invalid sequences (none is counted). */
	public GEDCOMBufferedReader(final Reader reader){
		super(reader);

		decoding = null;
		ansel = (reader instanceof AnselInputStreamReader anselReader? anselReader: null);
	}

	private GEDCOMBufferedReader(final DecodingReader decoding){
		super(decoding);

		this.decoding = decoding;
		ansel = null;
	}


	/** The number of byte sequences read so far that are not valid in the charset. */
	public int getInvalidSequences(){
		if(ansel != null)
			return ansel.getInvalidSequences();
		return (decoding != null? decoding.invalid: 0);
	}


	private static final class DecodingReader extends Reader{

		private final InputStream in;
		private final CharsetDecoder decoder;
		private final ByteBuffer bytes = ByteBuffer.allocate(BUFFER_SIZE);
		private boolean endOfInput;
		private boolean finished;
		private int invalid;


		private DecodingReader(final InputStream in, final Charset charset){
			this.in = in;
			decoder = charset.newDecoder()
				.onMalformedInput(CodingErrorAction.REPORT)
				.onUnmappableCharacter(CodingErrorAction.REPORT);
			//no bytes yet: read mode, empty
			bytes.limit(0);
		}

		@Override
		public int read(final char[] cbuf, final int off, final int len) throws IOException{
			if(len == 0)
				return 0;
			if(finished)
				return -1;

			final CharBuffer out = CharBuffer.wrap(cbuf, off, len);
			while(true){
				final CoderResult result = decoder.decode(bytes, out, endOfInput);
				if(result.isOverflow())
					return out.position() - off;
				if(result.isError()){
					if(!out.hasRemaining())
						return out.position() - off;

					invalid ++;
					bytes.position(bytes.position() + result.length());
					out.put('�');
					continue;
				}

				//underflow: all the bytes available were consumed
				if(endOfInput){
					if(decoder.flush(out).isOverflow())
						return out.position() - off;

					finished = true;
					return (out.position() > off? out.position() - off: -1);
				}
				if(out.position() > off)
					return out.position() - off;

				bytes.compact();
				final int count = in.read(bytes.array(), bytes.position(), bytes.remaining());
				if(count < 0)
					endOfInput = true;
				else
					bytes.position(bytes.position() + count);
				bytes.flip();
			}
		}

		@Override
		public void close() throws IOException{
			in.close();
		}

	}

}
