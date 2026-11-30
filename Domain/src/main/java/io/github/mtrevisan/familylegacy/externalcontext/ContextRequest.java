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

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;


/**
 * What to build a context of, and for whom.
 *
 * @param model	The file.
 * @param kind	What the context is about.
 * @param recordId	The individual the context is about; may be {@code null} only for {@link ContextKind#RESEARCH} (the whole file).
 * @param external	Whether the context goes out of this computer (a chat in the cloud, a program): the living are then masked, what is
 * 	restricted is left out, and the free text goes only if {@code allowFreeText}. {@code false} for a model that runs here.
 * @param allowFreeText	Whether the free text of the records (notes, transcriptions, descriptions) may go out; it always may stay here.
 * @param tokenBudget	About how many tokens the context may take at most (a token is counted as four characters); what does not fit is left out,
 * 	and the context says what.
 * @param findings	The findings of the Research Assistant to include (the ones about the records of the context are the ones used).
 * @param today	The date the context is made on (the privacy depends on it).
 * @param options	What is included on request (the siblings, where to look): none by default.
 */
public record ContextRequest(FLEFModel model, ContextKind kind, String recordId, boolean external, boolean allowFreeText, int tokenBudget,
		List<ContextFinding> findings, LocalDate today, Set<ContextOption> options){

	/** A budget that a person and the people around them fit in. */
	public static final int DEFAULT_TOKEN_BUDGET = 6000;


	/** A request with no option: what every context has. */
	public ContextRequest(final FLEFModel model, final ContextKind kind, final String recordId, final boolean external,
			final boolean allowFreeText, final int tokenBudget, final List<ContextFinding> findings, final LocalDate today){
		this(model, kind, recordId, external, allowFreeText, tokenBudget, findings, today, Set.of());
	}

	public ContextRequest{
		if(model == null || kind == null)
			throw new IllegalArgumentException("A request needs a model and a kind");
		if(kind != ContextKind.RESEARCH && (recordId == null || recordId.isBlank()))
			throw new IllegalArgumentException("A " + kind + " context needs the individual it is about");

		tokenBudget = (tokenBudget > 0? tokenBudget: DEFAULT_TOKEN_BUDGET);
		findings = List.copyOf(findings);
		options = (options != null? Set.copyOf(options): Set.of());
		if(today == null)
			today = LocalDate.now();
	}

}
