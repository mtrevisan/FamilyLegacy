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
/** The AI layer: what an AI may be given of a file (privacy gate, and in the next phases the context packages and the tools). */
open module io.github.mtrevisan.ai.context {
	requires io.github.mtrevisan.familylegacy.domain;
	requires org.apache.commons.lang3;
	requires org.slf4j;

	exports io.github.mtrevisan.familylegacy.ai.context;
	exports io.github.mtrevisan.familylegacy.ai.history;
	exports io.github.mtrevisan.familylegacy.ai.privacy;

	provides io.github.mtrevisan.familylegacy.externalcontext.ContextProvider
		with io.github.mtrevisan.familylegacy.ai.context.AiContextProvider;
	provides io.github.mtrevisan.familylegacy.externalcontext.HistoricalKnowledge
		with io.github.mtrevisan.familylegacy.ai.history.PackedHistory;
}
