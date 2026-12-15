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
package io.github.mtrevisan.familylegacy.exporter.gramps;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.Closeable;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;


/**
 * The text of one section of the document, kept in a temporary file (not in memory) once it is longer than a few hundred kilobytes: the
 * sections are filled in an order of their own (an event is met while writing a person), then written one after the other.
 * <p>
 * The methods do not declare {@link IOException}: a failure is an {@link UncheckedIOException}.
 */
final class SectionBuffer implements Closeable{

	/** The characters kept in memory before the text goes to the file. */
	private static final int THRESHOLD = 256 * 1024;
	private static final int COPY_BUFFER = 64 * 1024;

	private final StringBuilder memory = new StringBuilder();
	private Path file;
	private Writer out;
	private boolean empty = true;


	SectionBuffer append(final CharSequence text){
		if(text == null || text.isEmpty())
			return this;

		empty = false;
		memory.append(text);
		if(memory.length() >= THRESHOLD)
			spill();
		return this;
	}

	SectionBuffer append(final char c){
		empty = false;
		memory.append(c);
		return this;
	}

	SectionBuffer append(final Object value){
		return append(String.valueOf(value));
	}

	boolean isEmpty(){
		return empty;
	}

	/** Writes everything that was appended to the writer. */
	void copyTo(final Writer target) throws IOException{
		if(file == null){
			target.append(memory);
			return;
		}

		//(a second copy finds the writer already closed: the file holds everything)
		if(out != null){
			out.write(memory.toString());
			memory.setLength(0);
			out.close();
			out = null;
		}
		try(final BufferedReader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)){
			final char[] buffer = new char[COPY_BUFFER];
			int read;
			while((read = in.read(buffer)) >= 0)
				target.write(buffer, 0, read);
		}
	}

	private void spill(){
		try{
			if(file == null){
				file = Files.createTempFile("flef-gramps-", ".xml");
				out = new BufferedWriter(new OutputStreamWriter(Files.newOutputStream(file), StandardCharsets.UTF_8), COPY_BUFFER);
			}
			out.write(memory.toString());
			memory.setLength(0);
		}
		catch(final IOException e){
			throw new UncheckedIOException(e);
		}
	}

	@Override
	public void close() throws IOException{
		memory.setLength(0);
		if(out != null){
			out.close();
			out = null;
		}
		if(file != null){
			Files.deleteIfExists(file);
			file = null;
		}
	}

}
