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
package io.github.mtrevisan.familylegacy.io.grammar.typedefinitions;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.RecordLookup;

import java.util.List;


/**
 * A reference to another named type (built-in primitive, alias, struct, record, enum, or union) by name.
 */
public final class ScalarType extends TypeDefinition{

	public ScalarType(final String name){
		super(name);
	}


	@Override
	public void validate(final String contextPath, final FLEFRecord record, final RecordLookup model,
			final FLEFGrammar grammar, final List<String> errors){
		validate(ValidationPath.of(contextPath), record, model, grammar, errors);
	}

	/**
	 * Checks the value against the type, if it is one of the aliases of the protocol that has a check ({@code DateTime}, {@code Duration},
	 * {@code Uri}, {@code LocaleCode}, {@code SemVer}, {@code Coord}, {@code Int}, {@code Id}); any other type (text, the date in the
	 * notation of its calendar) is checked elsewhere.
	 */
	@Override
	public void validate(final ValidationPath path, final FLEFRecord record, final RecordLookup model,
			final FLEFGrammar grammar, final List<String> errors){
		final String value = record.getValue();
		if(value == null)
			return;

		final String problem = ScalarChecks.problem(getName(), value);
		if(problem != null)
			errors.add(I18N.tf("text.validate.message.scalar_invalid", getName(), value, path, problem));
	}

	@Override
	public String toString(){
		return getName();
	}

}
