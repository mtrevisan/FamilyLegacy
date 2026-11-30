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
package io.github.mtrevisan.familylegacy.ai.context;

import io.github.mtrevisan.familylegacy.externalcontext.ContextProvider;
import io.github.mtrevisan.familylegacy.externalcontext.ContextRequest;
import io.github.mtrevisan.familylegacy.externalcontext.ContextResult;
import io.github.mtrevisan.familylegacy.externalcontext.HistoricalKnowledge;
import io.github.mtrevisan.familylegacy.externalcontext.HistoricalKnowledges;
import io.github.mtrevisan.familylegacy.externalcontext.PromptInfo;

import java.util.List;


/**
 * The provider of the context for an AI that this plugin brings: the context of a person, of a family and of the research, curated (never
 * a dump of the records), passed through the privacy gate, and kept inside a budget of tokens. It reads the file and never changes it.
 */
public final class AiContextProvider implements ContextProvider{

	/** The identifier of this provider. */
	public static final String ID = "ai-context";


	private final HistoricalKnowledge history;


	/** Uses the historical dataset that is installed, if any. */
	public AiContextProvider(){
		this(HistoricalKnowledges.first().orElse(null));
	}

	/** @param history	The historical dataset to use, {@code null} for none (the contexts then have no historical lines). */
	public AiContextProvider(final HistoricalKnowledge history){
		this.history = history;
	}


	/** @return	The dataset the provider uses, {@code null} if none. */
	HistoricalKnowledge history(){
		return history;
	}

	@Override
	public boolean hasHistoricalData(){
		return (history != null);
	}

	@Override
	public String id(){
		return ID;
	}

	@Override
	public ContextResult build(final ContextRequest request){
		final Facts facts = new Facts(request, history);
		final String[] problem = new String[1];
		final ContextDocument document = switch(request.kind()){
			case PERSON -> PersonContext.build(facts, request.recordId(), problem);
			case FAMILY -> FamilyContext.build(facts, request.recordId(), problem);
			case RESEARCH -> ResearchContext.build(facts, request.recordId(), problem);
		};
		if(document == null)
			return ContextResult.unavailable(problem[0]);

		return document.render(request.tokenBudget());
	}

	@Override
	public List<PromptInfo> prompts(){
		return GenealogyPrompts.all();
	}

	@Override
	public ContextResult prompt(final ContextRequest request, final String promptId, final String focus){
		return PromptBuilder.build(this, request, promptId, focus);
	}

}
