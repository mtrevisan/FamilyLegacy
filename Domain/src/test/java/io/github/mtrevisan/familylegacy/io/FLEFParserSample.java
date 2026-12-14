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
package io.github.mtrevisan.familylegacy.io;

import io.github.mtrevisan.familylegacy.io.grammar.FLEFGrammarValidator;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.FLEFGrammar;
import io.github.mtrevisan.familylegacy.io.merger.manual.MergeGrammar;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;

import java.io.IOException;
import java.util.List;


/**
 * A development sample (not a test): parses a small text, writes it back and runs the schema and integrity checks, printing the result.
 */
public final class FLEFParserSample{

	private FLEFParserSample(){}


	public static void main(final String[] args) throws IOException{
		//with errors
		String text2 = """
			header {
			  date 2026-07-31
			  submitter.name Mario Rossi
			}
			records {
			  individual I1 {
			    side INVALID_VALUE
			    audit.creation.date 2026-07-31
			  }
			  event_participation EP1 {
			    event.event E999
			    participant.individual I1
			    role CHILD
			    audit.creation.date 2026-07-31
			  }
			}
		""";

		//without errors
		String text = """
			header {
			  protocol {
			    name Family LEgacy Format
			    version 0.2.0
			  }
			  source {
			    name My Genealogy Software
			    version 1.0.0
			  }
			  date 2026-07-31
			  submitter {
			    name Mario Rossi
			    contact {
			      value mario.rossi@example.com
			      type personal
			      audit.creation.date 2026-07-31
			    }
			  }
			  scope Example family
			}
			records {
			  individual I1 {
			    name {
			      part {
			        type given
			        value Mario
			      }
			      part {
			        type family
			        value ""\"
Rossi
Bianchi
""\"
			      }
			    }
			    side MALE
             note {
               text Individuo presente nel registro di nascita.
               audit.creation.date 2026-07-31
             }
			    audit.creation.date 2026-07-31
			  }
			  event E1 {
			    type BIRTH
			    detail {
			      date.value.point.single_date.full_date {
			        value 1894-03-17
			        calendar gregorian
			      }
			      audit.creation.date 2026-07-31
			    }
			    audit.creation.date 2026-07-31
			  }
			  event_participation EP1 {
			    event E1
			    participant.individual I1
			    role CHILD
			    audit.creation.date 2026-07-31
			  }
			}
			""";

		final FLEFGrammar grammar = MergeGrammar.instance();
		for(final String warning : grammar.getParseWarnings())
			System.out.println(warning);


		System.out.println();


		final FLEFGrammarValidator.ValidationResult validationResult = FLEFGrammarValidator.validate(grammar);
		System.out.println("Grammar check (errors):");
		for(final String error : validationResult.errors())
			System.out.println(error);
		System.out.println("Grammar check (warnings):");
		for(final String warning : validationResult.warnings())
			System.out.println(warning);


		System.out.println();


		final FLEFParser parser = new FLEFParser();
		final FLEFModel model = parser.parse(text);

		System.out.println(model);


		System.out.println();


		final FLEFWriter writer = FLEFWriter.createCompact();
		System.out.println(writer.writeToString(model));


		System.out.println();


		final FLEFValidator validator = new FLEFValidator(grammar);
		final List<String> errorsSchema = validator.validateSchema(model);
		System.out.println("Schema check:");
		for(final String error : errorsSchema)
			System.out.println(error);


		System.out.println();


		final List<String> errorsIntegrity = validator.validateIntegrity(model);
		System.out.println("Integrity check:");
		for(final String error : errorsIntegrity)
			System.out.println(error);
	}

}
