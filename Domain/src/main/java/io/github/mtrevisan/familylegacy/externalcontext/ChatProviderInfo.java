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
package io.github.mtrevisan.familylegacy.externalcontext;


/**
 * A provider of the built-in assistant, as the user chooses it.
 *
 * @param id	The identifier (it is remembered in the preferences).
 * @param name	What the user reads.
 * @param local	Whether the model runs on this computer: nothing leaves it, so the privacy rules of {@code LOCAL_ONLY} apply.
 * @param needsKey	Whether it needs an API key.
 * @param endpoint	The address to start from (the user may change it).
 * @param model	The model to start from (the user may change it: the names change faster than the application).
 * @param toolCalling	Whether the model can call the tools (without it the assistant cannot search the file).
 * @param vision	Whether the model can read images.
 * @param streaming	Whether the answer comes piece by piece.
 * @param note	What the user should know before choosing it, empty if nothing.
 */
public record ChatProviderInfo(String id, String name, boolean local, boolean needsKey, String endpoint, String model, boolean toolCalling,
		boolean vision, boolean streaming, String note){

	@Override
	public String toString(){
		return name;
	}

}
