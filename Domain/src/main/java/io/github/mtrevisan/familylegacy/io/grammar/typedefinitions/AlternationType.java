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

import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;


/**
 * An unnamed alternation between two or more types, written as {@code TypeA | TypeB} (e.g. {@code CalendarType | Text}).
 */
	public final class AlternationType extends TypeDefinition{

	private final List<TypeDefinition> alternatives;


	public AlternationType(final List<TypeDefinition> alternatives){
		super(null);

		this.alternatives = List.copyOf(alternatives);
	}


	public List<TypeDefinition> getAlternatives(){
		return alternatives;
	}

	@Override
	public void validate(final String contextPath, final FLEFRecord record, final RecordLookup model,
			final FLEFGrammar grammar, final List<String> errors){
		validate(ValidationPath.of(contextPath), record, model, grammar, errors);
	}

	@Override
	public void validate(final ValidationPath path, final FLEFRecord record, final RecordLookup model, final FLEFGrammar grammar,
			final List<String> errors){
		//the alternatives are alternatives: one that holds is enough (each is tried on its own, and its errors are kept only if none holds)
		for(final TypeDefinition alternative : alternatives){
			final List<String> attempt = new ArrayList<>(0);
			switch(grammar.dereference(alternative)){
				case StructType structType -> structType.validate(path, record, model, grammar, attempt);
				case EnumType enumType -> enumType.validate(path, record, model, grammar, attempt);
				case UnionType unionType -> unionType.validate(path, record, model, grammar, attempt);
				case AlternationType alternationType -> alternationType.validate(path, record, model, grammar, attempt);
				case ReferenceType refType -> refType.validate(path, record, model, grammar, attempt);
				case ScalarType scalarType -> scalarType.validate(path, record, model, grammar, attempt);
				default -> attempt.add(StringUtils.EMPTY);
			}
			if(attempt.isEmpty())
				return;
		}

		errors.add(I18N.tf("text.validate.message.alternation_no_match", path, record));
	}

	@Override
	public String toString(){
		return String.join(" | ", alternatives.stream().map(Object::toString).toList());
	}

}
