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

import io.github.mtrevisan.familylegacy.sources.EvidenceTrace;


/** How the verdict of an Evidence Trace is put in words for an AI: the verdict is computed by the application, never by the model. */
public final class EvidenceWording{

	private EvidenceWording(){}


	/** @return	What the verdict means, in a few words. */
	public static String verdict(final EvidenceTrace.Verdict verdict){
		return switch(verdict){
			case UNDOCUMENTED -> "undocumented (no source says where it comes from)";
			case CONTRADICTED -> "contradicted (cited, but no citation supports it)";
			case UNCONTESTED -> "supported and uncontested";
			case SETTLED -> "contested and settled by a conclusion of the researcher";
			case BEST_SUPPORTED -> "contested, better supported than the alternatives, no conclusion yet";
			case OPEN -> "contested and still open";
		};
	}

}
