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

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;


/**
 * {@code Xref&lt;Target&gt;}.
 */
public final class ReferenceType extends TypeDefinition{

	/** The name of the union of the kinds of record of a file. */
	private static final String RECORD_UNION_NAME = "Record";

	private final String targetTypeName;
	private final boolean voidable;
	/** The tags of the records that are of the target kind (in lowercase), found on first use; {@code null} if not known yet. */
	private volatile Set<String> targetTags;


	public ReferenceType(final String name, final String targetTypeName, final boolean voidable){
		super(name);

		this.targetTypeName = targetTypeName;
		this.voidable = voidable;
	}


	public String getTargetTypeName(){
		return targetTypeName;
	}

	public boolean isVoidable(){
		return voidable;
	}

	@Override
	public void validate(final String contextPath, final FLEFRecord record, final RecordLookup model,
			final FLEFGrammar grammar, final List<String> errors){
		validate(ValidationPath.of(contextPath), record, model, grammar, errors);
	}

	@Override
	public void validate(final ValidationPath path, final FLEFRecord record, final RecordLookup model, final FLEFGrammar grammar,
			final List<String> errors){
		// Syntactic validation: Check if node is a reference format
		final FLEFRecord referencedRecord = model.getRecordById(record.getValue());
		if(referencedRecord == null)
			errors.add(I18N.tf("text.validate.message.expected_reference", path, record));
		else if(!isOfTargetKind(referencedRecord, grammar))
			errors.add(wrongKindMessage(path.toString(), record.getValue(), referencedRecord, grammar));
	}

	/**
	 * The kind of the record that is referenced MUST be the kind of the target (a reference to an individual cannot point to a place).
	 * The kinds of the grammar are the arms of the {@code Record} union: the target (a type) is found there, with the tags (the kinds)
	 * that name it. A target that is not one of them (a type that is not a record) is not checked.
	 *
	 * @param referenced	The record that the reference points to.
	 * @param grammar	The grammar.
	 * @return	Whether the record is of the kind of the target (the case of its tag is not relevant).
	 */
	public boolean isOfTargetKind(final FLEFRecord referenced, final FLEFGrammar grammar){
		final Set<String> tags = targetTags(grammar);
		if(tags.isEmpty())
			return true;

		final String tag = referenced.getTag();
		return (tag != null && tags.contains(tag.toLowerCase(Locale.ROOT)));
	}

	/** @return	The message of a reference to a record of another kind than the target. */
	public String wrongKindMessage(final String path, final String target, final FLEFRecord referenced, final FLEFGrammar grammar){
		return I18N.tf("text.validate.message.reference_wrong_kind", target, path, referenced.getTag(), targetTags(grammar));
	}

	private Set<String> targetTags(final FLEFGrammar grammar){
		Set<String> tags = targetTags;
		if(tags == null){
			tags = new HashSet<>(2);
			if(grammar.getType(RECORD_UNION_NAME) instanceof UnionType union)
				for(final Map.Entry<String, TypeDefinition> choice : union.getChoices().entrySet())
					if(targetTypeName.equals(choice.getValue().getName()))
						tags.add(choice.getKey().toLowerCase(Locale.ROOT));
			targetTags = tags;
		}
		return tags;
	}

	@Override
	public String toString(){
		return "Xref<" + targetTypeName + ">";
	}

}
