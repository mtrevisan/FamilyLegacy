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

import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.FLEFGrammar;
import io.github.mtrevisan.familylegacy.io.merger.manual.MergeGrammar;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import org.apache.commons.lang3.StringUtils;

import java.util.List;


/**
 * A development sample (not a test): validates a small model against the grammar and prints the errors.
 */
public final class FLEFValidatorSample{

	private FLEFValidatorSample(){}


	public static void main(final String[] args) throws Exception{
		final FLEFGrammar grammar = MergeGrammar.instance();

		final FLEFParser parser = new FLEFParser();
		final FLEFModel model = parser.parse("""
			header {
			  protocol {
			    name Family LEgacy Format
			    version 0.2.0
			  }
			  source {
			    system_id MyGenealogySoftware
			  }
			  date 2026-08-09
			  submitter {
			    name Test User
			  }
			}
			records {
			  individual {
			    id @I1@
			    name {
			      part {
			        type given
			        value John
			      }
			    }
			    modification {
			      creation {
			        date 2026-08-09
			      }
			    }
			  }
			  relationship {
			    id @R1@
			    subject {
			      individual @I1@
			    }
			    target {
			      individual @I1@
			    }
			    type biological_child
			    modification {
			      creation {
			        date 2026-08-09
			      }
			    }
			  }
			}
			""");

		final FLEFValidator validator = new FLEFValidator(grammar);
		final List<FLEFValidator.ValidationError> errors = validator.validateAllStructured(model);

		System.out.println("Validation errors: " + errors.size());
		for(final FLEFValidator.ValidationError e : errors)
			System.out.println("  - " + e.message()
				+ (e.hasRecord()? "   [record: " + e.recordId() + "]": StringUtils.EMPTY));
	}

}
