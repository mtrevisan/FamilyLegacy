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
package io.github.mtrevisan.familylegacy.social;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.RecordDisplay;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;

import java.util.ArrayList;
import java.util.List;


/** The words of the answer to "why are these two individuals connected?", in the language of the application. */
public final class FanConnectionText{

	/** The most events, groups and sources written one by one. */
	static final int MAX_LISTED = 12;


	private FanConnectionText(){}


	/**
	 * @param connection	the answer
	 * @param model	the model the answer was built from
	 * @return	the lines of the answer: a heading for each thing the two have in common, followed by the things themselves (indented)
	 */
	public static List<String> lines(final FanConnection connection, final FLEFModel model){
		final List<String> lines = new ArrayList<>();
		if(connection.isEmpty()){
			lines.add(I18N.tf("text.fan.connection.none", connection.firstName(), connection.secondName()));
			return lines;
		}

		if(connection.kinship() != null){
			lines.add(I18N.t("text.fan.connection.kinship"));
			lines.add("  " + connection.kinship());
		}
		if(!connection.relationshipTypes().isEmpty()){
			lines.add(I18N.t("text.fan.connection.relationships"));
			final List<String> types = new ArrayList<>(connection.relationshipTypes().size());
			for(final String type : connection.relationshipTypes())
				types.add(I18N.t("enum.relationship.type." + type, type));
			lines.add("  " + String.join(", ", types));
		}
		if(!connection.events().isEmpty()){
			lines.add(I18N.tf("text.fan.connection.events", connection.events().size()));
			int count = 0;
			for(final FanConnection.SharedEvent event : connection.events()){
				if(count ++ == MAX_LISTED){
					lines.add("  …");
					break;
				}

				final FLEFRecord record = model.getRecordById(event.eventId());
				lines.add("  " + (record != null? RecordDisplay.describe(record, model): event.eventId()) + " ("
					+ FanText.roleLabel(event.firstRole()) + " / " + FanText.roleLabel(event.secondRole()) + ")");
			}
		}
		if(!connection.groupIds().isEmpty()){
			lines.add(I18N.tf("text.fan.connection.groups", connection.groupIds().size()));
			lines.addAll(describe(connection.groupIds(), model));
		}
		if(!connection.places().isEmpty()){
			lines.add(I18N.tf("text.fan.connection.places", connection.places().size()));
			lines.add("  " + String.join("; ", connection.places()));
		}
		if(!connection.sourceIds().isEmpty()){
			lines.add(I18N.tf("text.fan.connection.sources", connection.sourceIds().size()));
			lines.addAll(describe(connection.sourceIds(), model));
		}
		return lines;
	}

	private static List<String> describe(final List<String> ids, final FLEFModel model){
		final List<String> lines = new ArrayList<>();
		for(final String id : ids){
			if(lines.size() == MAX_LISTED){
				lines.add("  …");
				break;
			}

			final FLEFRecord record = model.getRecordById(id);
			lines.add("  " + (record != null? RecordDisplay.describe(record, model): id));
		}
		return lines;
	}

}
