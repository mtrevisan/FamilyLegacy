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

import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;

import java.util.List;


/**
 * Common contract for applying structural modifications to projection views
 * (biological tree, ego network, etc.).
 */
public interface ProjectionMutator{

	/**
	 * Creates a relationship between two entities.
	 *
	 * @param subjectId the subject entity id
	 * @param targetId  the target entity id
	 * @param type      the relationship type
	 */
	void createRelationship(String subjectId, String targetId, String type);

	/**
	 * Creates a relationship between two entities, with other structures in it (a citation of the source that proves it).
	 *
	 * @param subjectId the subject entity id
	 * @param targetId  the target entity id
	 * @param type      the relationship type
	 * @param extras    the structures to add to the relationship, before its audit (each is a new one: it is not copied)
	 */
	default void createRelationship(final String subjectId, final String targetId, final String type, final List<FLEFRecord> extras){
		createRelationship(subjectId, targetId, type);
	}

	/**
	 * Removes a list of relationship records by their IDs.
	 *
	 * @param relationshipIds list of relationship record IDs to remove
	 */
	void removeRelationships(List<String> relationshipIds);

	/**
	 * Removes an entity record together with every record that references it.
	 *
	 * @param record         the entity record to remove
	 * @param currentFocusId the current root or ego ID
	 */
	void removeEntity(FLEFRecord record, String currentFocusId);

	/**
	 * Invalidates projection indices and notifies listeners of structural changes.
	 *
	 * @param currentFocusId the current root or ego ID
	 */
	void invalidateAndNotifyTreeChanged(String currentFocusId);

}
