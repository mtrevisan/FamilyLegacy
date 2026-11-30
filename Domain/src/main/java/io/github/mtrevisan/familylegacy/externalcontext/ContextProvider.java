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
 * What makes the context that is given to an AI. It is a plugin (the application works without it, and without any AI): found as a
 * {@link java.util.ServiceLoader} provider in a jar {@code ai-*.jar} of the plugins directory, see {@link ContextProviders}.
 */
public interface ContextProvider{

	/** @return	A stable identifier of the provider. */
	String id();

	/**
	 * @param request	What to make a context of.
	 * @return	The context, or the reason why there is none; never {@code null}.
	 */
	ContextResult build(ContextRequest request);

	/** @return	Whether a historical dataset is installed (the contexts then say which state a place was under, and can say where to look). */
	default boolean hasHistoricalData(){
		return false;
	}

	/** @return	The genealogy prompts the provider offers (none by default). */
	default List<PromptInfo> prompts(){
		return List.of();
	}

	/**
	 * Makes a prompt: the task and the rules of how to answer, followed by the context it needs.
	 *
	 * @param request	The file and for whom; the individual it is about (the kind of the request is replaced by the one the prompt needs).
	 * @param promptId	The prompt.
	 * @param focus	What the researcher wants to know in particular, {@code null} if nothing.
	 * @return	The prompt as one text (the Markdown of the result), or the reason why there is none; never {@code null}.
	 */
	default ContextResult prompt(final ContextRequest request, final String promptId, final String focus){
		return ContextResult.unavailable("This provider has no prompts");
	}

}
