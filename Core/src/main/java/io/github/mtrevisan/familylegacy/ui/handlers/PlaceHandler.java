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
package io.github.mtrevisan.familylegacy.ui.handlers;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceRelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.ui.api.RecordDialog;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;

import java.awt.Window;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;


/**
 * Handler for PLACE records.
 */
public class PlaceHandler extends AbstractRecordTypeHandler<RecordDialog>{

	public static final String TYPE = PlaceReader.TYPE;
	public static final String ID_PREFIX = PlaceReader.ID_PREFIX;


	/** Identifies, in the model, the index of the containers of each place. */
	private static final Object CONTAINERS_KEY = new Object();

	private static final class SingletonHelper{
		private static final PlaceHandler INSTANCE = new PlaceHandler();
	}


	public static PlaceHandler getInstance(){
		return SingletonHelper.INSTANCE;
	}


	@Override
	public String getLabel(){
		return I18N.t("confirmation.exist_record.place");
	}

	@Override
	public String getType(){
		return TYPE;
	}

	public static boolean isOfType(final FLEFRecord record){
		return PlaceReader.isOfType(record);
	}

	@Override
	public String getIdPrefix(){
		return ID_PREFIX;
	}

	/** The places that contain each place (the targets of its relationships), in the order of the file. */
	private static Map<String, List<String>> containersOf(final FLEFModel model){
		final Map<String, List<String>> containers = new HashMap<>();
		for(final FLEFRecord placeRelationship : model.getRecordsByType(PlaceRelationshipHandler.TYPE)){
			final String subjectId = placeRelationship.extractReferencedId(PlaceRelationshipReader.TAG_SUBJECT, TYPE);
			final String targetId = placeRelationship.extractReferencedId(PlaceRelationshipReader.TAG_TARGET, TYPE);
			if(subjectId != null && targetId != null)
				containers.computeIfAbsent(subjectId, k -> new ArrayList<>(1))
					.add(targetId);
		}
		return containers;
	}

	@Override
	public String getDisplayText(final FLEFRecord record, final FLEFModel model){
		if(record == null)
			return GUIHelper.EMPTY_TEXT;

		final String id = record.getId();
		if(id == null)
			return PlaceCitationHandler.getInstance()
				.getDisplayText(record, model);

		final String type = PlaceReader.extractType(record);

		final String primaryName = PlaceReader.extractPrimaryName(record);
		if(primaryName == null)
			return "[" + id + "]";

		// Reconstruct the full hierarchical path by walking up parent relationships
		final List<String> pathNames = new ArrayList<>();
		pathNames.add(primaryName);

		if(model != null){
			String currentId = id;
			final Set<String> visited = new HashSet<>();
			visited.add(currentId);
			//(the containers of each place, from an index that the model keeps until it changes: not a scan of all the relationships for each
			//level of each place of a list)
			final Map<String, List<String>> containers = model.derived(CONTAINERS_KEY, () -> containersOf(model));

			while(true){
				String parentId = null;
				String parentName = null;

				for(final String objId : containers.getOrDefault(currentId, List.of()))
					if(visited.add(objId)){
						final FLEFRecord parentRecord = model.getRecordById(objId);
						if(parentRecord != null){
							parentName = PlaceReader.extractPrimaryName(parentRecord);

							parentId = objId;

							break;
						}
					}

				if(parentName == null)
					break;

				pathNames.add(parentName);
				currentId = parentId;
			}
		}

		return String.join(", ", pathNames) + " [" + id + "]";
	}

	@Override
	public RecordDialog createNewDialog(final Window parent, final FLEFModel model){
		return RecordDialogs.createNew(TYPE, parent, model);
	}

	@Override
	public RecordDialog createEditDialog(final Window parent, final FLEFModel model, final FLEFRecord record){
		return RecordDialogs.createEdit(TYPE, parent, model, record);
	}


}
