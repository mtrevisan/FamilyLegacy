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
package io.github.mtrevisan.familylegacy.io.grammar;

import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.FLEFGrammar;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.TypeDefinition;
import io.github.mtrevisan.familylegacy.io.merger.manual.MergeGrammar;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;


/**
 * A development sample (not a test): parses the grammar and prints a summary of its types and the result of its validation.
 */
public final class FLEFGrammarSample{

	private FLEFGrammarSample(){}


	public static void main(final String[] args) throws Exception{
		final FLEFGrammar grammar = MergeGrammar.instance();

		System.out.println("File definition: " + (grammar.getFileDefinition() != null
			? grammar.getFileDefinition().name()
			: "<none>"));
		System.out.println("Total top-level types: " + grammar.getTypeNames().size());

		final Map<String, Integer> counts = new LinkedHashMap<>();
		final Collection<TypeDefinition> types = grammar.getTypes()
			.values();
		for(final TypeDefinition type : types){
			final String kind = type.getClass()
				.getSimpleName();
			counts.merge(kind, 1, Integer::sum);
		}
		counts.forEach((k, v) -> System.out.println("  " + k + ": " + v));

		final FLEFGrammarValidator.ValidationResult result = FLEFGrammarValidator.validate(grammar);

		System.out.println("Warnings (" + result.warnings().size() + "):");
		result.warnings().forEach(w -> System.out.println("  - " + w));

		System.out.println("Errors (" + result.errors().size() + "):");
		result.errors().forEach(e -> System.out.println("  - " + e));

		System.out.println(result.isValid()? "VALID grammar.": "INVALID grammar.");

		if(!result.isValid())
			System.exit(1);
	}

}
