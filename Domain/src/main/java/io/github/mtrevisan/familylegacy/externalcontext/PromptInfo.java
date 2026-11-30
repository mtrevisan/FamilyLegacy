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
 * A genealogy prompt that a provider of context offers: a task for an AI (explain the conflicts, suggest the records that may exist...) that
 * comes with the context it needs and the rules of how to answer. The text is one for every way it is used (an MCP client, the window
 * "Copy Context for AI"): a prompt is plain text plus a context, so it works with any AI.
 *
 * @param id	Identifies the prompt ({@code conflict_analysis}).
 * @param title	What it is called.
 * @param description	What it asks, in a sentence.
 * @param kind	The context it needs.
 * @param needsIndividual	Whether the context is of an individual (a research prompt may be of the whole file).
 * @param tokenBudget	About how many tokens the context of the prompt takes at most.
 */
public record PromptInfo(String id, String title, String description, ContextKind kind, boolean needsIndividual, int tokenBudget){

	@Override
	public String toString(){
		return title;
	}

}
