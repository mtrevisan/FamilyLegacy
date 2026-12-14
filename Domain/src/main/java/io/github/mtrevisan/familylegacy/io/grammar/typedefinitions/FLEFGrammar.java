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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;


/**
 * In-memory representation of a parsed FLEF (.gedg) grammar file.
 * <p>
 * A grammar is composed of exactly one {@link FileDefinition} (the {@code file ... { ... }} statement) plus a set of
 * named top-level {@link TypeDefinition}s: scalar aliases, enums, structs, records, and {@code oneof} unions.
 */
public final class FLEFGrammar{

	/**
	 * Primitive terminal types that RHS of an {@code alias} may resolve to; they are not themselves defined types.
	 */
	public static final Set<String> PRIMITIVE_TYPES = Set.of("string", "bool", "int");

	/** The classpath resource of the grammar of the current version of the format (the only place that names it). */
	public static final String CURRENT_RESOURCE = "/gedg/flef_0.2.0.gedg";


	private static final String HEADER_TAG = "header";


	private final FileDefinition fileDefinition;
	private final Map<String, TypeDefinition> types;
	private final List<String> parseWarnings;


	public FLEFGrammar(final FileDefinition fileDefinition,
			final Map<String, TypeDefinition> types, final List<String> parseWarnings){
		this.fileDefinition = fileDefinition;
		this.types = new LinkedHashMap<>(types);
		this.parseWarnings = List.copyOf(parseWarnings);
	}


	public FileDefinition getFileDefinition(){
		return fileDefinition;
	}

	/**
	 * The type of the header: the type of the legacy {@code header} field of the file, or else the {@code header} arm of the record
	 * union.
	 *
	 * @return	The (possibly not yet resolved) type of the header, or {@code null} if the grammar does not define it.
	 */
	public TypeDefinition getHeaderType(){
		if(fileDefinition == null)
			return null;
		if(fileDefinition.headerField() != null)
			return fileDefinition.headerField().type();

		final FieldDefinition recordsField = fileDefinition.recordsField();
		return (recordsField != null && types.get(recordsField.type().getName()) instanceof UnionType union
			? union.getChoices().get(HEADER_TAG)
			: null);
	}

	/** How many aliases are followed to the type: more than a grammar can have, so that a cycle ends. */
	private static final int MAX_ALIAS_HOPS = 100;


	public TypeDefinition getType(final String name){
		return types.get(name);
	}

	/**
	 * Follows the aliases of a symbolic type ({@code alias A = B}, {@code alias B = struct{...}}) down to the type that has a body.
	 *
	 * @return	The type that has a body (struct, union, enum...), or the type itself if it is a primitive or an alias of one (its name tells the
	 * 	check to make), or if the aliases make a cycle.
	 */
	public TypeDefinition dereference(final TypeDefinition type){
		TypeDefinition current = type;
		for(int hops = 0; hops < MAX_ALIAS_HOPS && current instanceof ScalarType scalar; hops ++){
			final TypeDefinition next = types.get(scalar.getName());
			if(next == null || next == current)
				return type;
			if(!(next instanceof ScalarType))
				return next;

			current = next;
		}
		return type;
	}

	public boolean hasType(final String name){
		return types.containsKey(name);
	}

	public Set<String> getTypeNames(){
		return types.keySet();
	}

	public Map<String, TypeDefinition> getTypes(){
		return types;
	}

	/**
	 * Non-fatal issues detected while parsing (e.g. duplicate type definitions).
	 */
	public List<String> getParseWarnings(){
		return parseWarnings;
	}

}
