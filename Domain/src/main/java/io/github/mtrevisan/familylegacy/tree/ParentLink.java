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
package io.github.mtrevisan.familylegacy.tree;

import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;


/**
 * How a child is linked to a parent, as the tree draws it: a solid line for a biological link, a line of long dashes when the link is
 * the generic "child" (it is not known whether it is by birth), a dotted line for an adoptive, foster, guarded or step link.
 * <p>
 * The constants are ordered by how much they say against a birth link, so that the "strongest" of two links is the one with the greater
 * ordinal.
 */
public enum ParentLink{

	BIOLOGICAL,
	UNKNOWN,
	NON_BIOLOGICAL;


	/** @return the kind of a link of that relationship type ({@code UNKNOWN} for the generic child type and for no type) */
	public static ParentLink of(final String type){
		if(RelationshipReader.isTypeBiologicalChild(type))
			return BIOLOGICAL;
		if(type == null || RelationshipReader.ENUM_TYPE_CHILD.equals(type))
			return UNKNOWN;
		return NON_BIOLOGICAL;
	}

	/** @return the one of the two that says the most against a birth link */
	public static ParentLink strongest(final ParentLink a, final ParentLink b){
		return (a.compareTo(b) >= 0? a: b);
	}

}
