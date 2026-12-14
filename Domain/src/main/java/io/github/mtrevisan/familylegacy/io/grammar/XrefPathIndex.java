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

import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.AlternationType;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.Cardinality;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.FLEFGrammar;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.FieldDefinition;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.ReferenceType;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.ScalarType;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.StructType;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.TypeDefinition;
import io.github.mtrevisan.familylegacy.io.grammar.typedefinitions.UnionType;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.apache.commons.lang3.StringUtils;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;


public final class XrefPathIndex{

	public static final String RECORD_UNION_NAME = "Record";
	private static final String STAR_INDEX = "[*]";

	// Maps the target record type (e.g., "IndividualRecord") to a set of full paths leading to it
	private static final Map<String, Set<String>> XREF_PATHS = new HashMap<>();


	private static volatile boolean initialized;


	/** How many aliases are followed to the type: more than a grammar can have, so that a cycle of aliases ends. */
	public static final int MAX_ALIAS_HOPS = 100;


	private XrefPathIndex(){}


	public static boolean isInitialized(){
		return initialized;
	}

	/**
	 * Extracts and caches all Xref paths starting exclusively from the main top-level records
	 * defined within the "Record" union type of the grammar.
	 */
	public static synchronized void initialize(final FLEFGrammar grammar){
		if(grammar == null || initialized)
			return;

		// Locate the "Record" union definition
		final TypeDefinition recordTypeDef = grammar.getType(RECORD_UNION_NAME);
		if(recordTypeDef instanceof UnionType recordUnion){
			// Iterate over each alternative/choice inside the Record union (e.g., individual, place, event, etc.)
			final Set<Map.Entry<String, TypeDefinition>> choices = recordUnion.getChoices().entrySet();
			for(final Map.Entry<String, TypeDefinition> choice : choices){
				final String recordWrapperName = choice.getKey();
				TypeDefinition choiceType = choice.getValue();

				// Resolve scalar type aliases if any
				//(two aliases that name each other make a cycle that is not a self-reference: the hops are bounded)
				int hops = 0;
				while(choiceType instanceof ScalarType scalar && grammar.hasType(scalar.getName()) && hops ++ < MAX_ALIAS_HOPS){
					final TypeDefinition next = grammar.getType(scalar.getName());
					if(next == choiceType)
						break;

					choiceType = next;
				}

				// Collect paths starting from this record type wrapper
				collectPaths(choiceType, grammar, recordWrapperName, Collections.newSetFromMap(new IdentityHashMap<>()));
			}
		}

		//(a grammar without the union, or with none that references anything, leaves the index to be built by the next one: an index that is
		//marked as built and has nothing would leave dangling references after a merge or a delete, with no error)
		initialized = !XREF_PATHS.isEmpty();
	}

	/**
	 * Returns all full Xref paths that point to the specified target record type
	 * (e.g., "IndividualRecord").
	 *
	 * @param targetRecordType the target record type name (e.g. "IndividualRecord")
	 * @return a set of matching full Xref paths
	 */
	public static synchronized Set<String> getPaths(final String targetRecordType){
		if(StringUtils.isEmpty(targetRecordType))
			return Collections.emptySet();

		final Set<String> paths = XREF_PATHS.get(targetRecordType);
		return (paths != null? Collections.unmodifiableSet(paths): Collections.emptySet());
	}

	private static void collectPaths(TypeDefinition typeDef, final FLEFGrammar grammar, final String currentPath,
			final Set<TypeDefinition> visiting){
		if(typeDef == null)
			return;

		// Resolve scalar type aliases (a self-referencing alias stops the resolution)
		int hops = 0;
		while(typeDef instanceof ScalarType scalar && grammar.hasType(scalar.getName()) && hops ++ < MAX_ALIAS_HOPS){
			final TypeDefinition next = grammar.getType(scalar.getName());
			if(next == typeDef)
				break;

			typeDef = next;
		}

		// Cycle guard: a type already being expanded along the current path is not expanded again
		if(!(typeDef instanceof ReferenceType) && !visiting.add(typeDef))
			return;
		try{
			collectPathsOf(typeDef, grammar, currentPath, visiting);
		}
		finally{
			visiting.remove(typeDef);
		}
	}

	private static void collectPathsOf(final TypeDefinition typeDef, final FLEFGrammar grammar, final String currentPath,
			final Set<TypeDefinition> visiting){

		// If the terminal type is a ReferenceType, index the path by its target record type
		if(typeDef instanceof ReferenceType refType){
			if(!currentPath.isEmpty()){
				final String targetTypeName = refType.getTargetTypeName();
				XREF_PATHS.computeIfAbsent(targetTypeName, k -> new HashSet<>())
					.add(currentPath);
			}
		}
		else if(typeDef instanceof StructType structType){
			final List<FieldDefinition> fieldDefinitions = structType.getFields();
			for(final FieldDefinition fieldDef : fieldDefinitions){
				final String fieldName = fieldDef.name();
				// Check if the field cardinality allows multiple items (* or +)
				final boolean isMultiple = (fieldDef.cardinality() == Cardinality.ZERO_OR_MORE
					|| fieldDef.cardinality() == Cardinality.ONE_OR_MORE);
				final String segment = fieldName + (isMultiple? STAR_INDEX: StringUtils.EMPTY);

				final String nextPath = (currentPath.isEmpty()
					? segment
					: FLEFRecordHelper.composePath(currentPath, segment));
				collectPaths(fieldDef.type(), grammar, nextPath, visiting);
			}
		}
		else if(typeDef instanceof UnionType unionType){
			final Set<Map.Entry<String, TypeDefinition>> choices = unionType.getChoices().entrySet();
			for(final Map.Entry<String, TypeDefinition> choice : choices){
				final String choiceName = choice.getKey();
				final String nextPath = (currentPath.isEmpty()
					? choiceName
					: FLEFRecordHelper.composePath(currentPath, choiceName));
				collectPaths(choice.getValue(), grammar, nextPath, visiting);
			}
		}
		else if(typeDef instanceof AlternationType altType){
			final List<TypeDefinition> alternatives = altType.getAlternatives();
			for(final TypeDefinition alt : alternatives)
				collectPaths(alt, grammar, currentPath, visiting);
		}
	}

}
