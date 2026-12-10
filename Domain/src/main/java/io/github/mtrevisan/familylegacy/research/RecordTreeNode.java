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
package io.github.mtrevisan.familylegacy.research;

import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;


/**
 * A node of a tree of records shown by a board dialog (the context tree, the research tree): the kind of the node, the record it
 * stands for, its label and its children, and the filtering of a tree by its labels.
 *
 * @param <K>	The kind of the nodes.
 * @param <N>	The concrete type of the nodes.
 */
public abstract class RecordTreeNode<K extends Enum<K>, N extends RecordTreeNode<K, N>>{

	final K kind;
	final FLEFRecord record;
	final String label;
	final List<N> children = new ArrayList<>();


	RecordTreeNode(final K kind, final FLEFRecord record, final String label){
		this.kind = kind;
		this.record = record;
		this.label = label;
	}


	/** @return	This node, as its concrete type. */
	abstract N self();

	/** @return	A node like this one, without the children. */
	abstract N copyWithoutChildren();


	public K kind(){
		return kind;
	}

	/** The underlying record, {@code null} for the synthetic nodes. */
	public FLEFRecord record(){
		return record;
	}

	public String label(){
		return label;
	}

	public List<N> children(){
		return children;
	}

	/** Number of descendants of the given kind. */
	public int count(final K descendantKind){
		int count = 0;
		for(final N child : children){
			if(child.kind == descendantKind)
				count ++;
			count += child.count(descendantKind);
		}
		return count;
	}

	/**
	 * Returns a copy of the subtree that keeps only the branches whose label (or a descendant's) contains the text. A
	 * node whose own label matches is kept with all its children.
	 *
	 * @param needle	The text to look for, case-insensitive.
	 * @return	The pruned copy, or {@code null} if nothing in the subtree matches.
	 */
	public N filter(final String needle){
		if(StringUtils.isBlank(needle))
			return self();

		return filter(containing(needle.trim()
			.toLowerCase(Locale.ROOT)));
	}

	/**
	 * Keeps the nodes whose label the matcher accepts and the ones that have such a node below them (a matching node keeps its whole
	 * subtree).
	 *
	 * @return	The pruned copy, or {@code null} if nothing in the subtree matches.
	 */
	public N filter(final Predicate<String> matcher){
		if(matcher.test(label))
			return self();

		final N copy = copyWithoutChildren();
		for(final N child : children){
			final N filtered = child.filter(matcher);
			if(filtered != null)
				copy.children.add(filtered);
		}
		return (!copy.children.isEmpty()? copy: null);
	}

	private static Predicate<String> containing(final String lowerCaseNeedle){
		return text -> text.toLowerCase(Locale.ROOT).contains(lowerCaseNeedle);
	}

}
