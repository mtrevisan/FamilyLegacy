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

import java.util.List;


/**
 * A context for an AI. The same text and the same data are given for the same file and the same request: nothing in it depends on the
 * time or on chance.
 *
 * @param markdown	The context as Markdown, with stable headings; every record is named by its address ({@code flef:I12}).
 * @param json	The same context as JSON: the sections, each with its lines and the addresses they name.
 * @param estimatedTokens	About how many tokens the Markdown takes.
 * @param omitted	What was left out and why (the budget, a limit of the list, the privacy), in words; empty if nothing.
 * @param problem	Why there is no context (the individual does not exist, or may not be given), {@code null} if there is one.
 */
public record ContextResult(String markdown, String json, int estimatedTokens, List<String> omitted, String problem){

	public ContextResult{
		omitted = List.copyOf(omitted);
	}


	/** @return	The answer when no context can be made. */
	public static ContextResult unavailable(final String problem){
		return new ContextResult("", "{}", 0, List.of(), problem);
	}

	/** @return	Whether there is a context. */
	public boolean isAvailable(){
		return (problem == null);
	}

}
