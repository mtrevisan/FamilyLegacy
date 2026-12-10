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

import io.github.mtrevisan.familylegacy.events.EventSummary;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.ui.api.RecordDialog;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import org.apache.commons.lang3.StringUtils;

import java.awt.Window;
import java.util.List;


public class EventParticipationHandler extends AbstractRecordTypeHandler<RecordDialog>{

	public static final String TYPE = EventParticipationReader.TYPE;
	public static final String ID_PREFIX = EventParticipationReader.ID_PREFIX;


	private static final class SingletonHelper{
		private static final EventParticipationHandler INSTANCE = new EventParticipationHandler();
	}


	public static EventParticipationHandler getInstance(){
		return SingletonHelper.INSTANCE;
	}


	@Override
	public String getLabel(){
		return I18N.t("confirmation.exist_record.event_participation");
	}

	@Override
	public String getType(){
		return TYPE;
	}

	public static boolean isOfType(final FLEFRecord record){
		return EventParticipationReader.isOfType(record);
	}

	@Override
	public String getIdPrefix(){
		return ID_PREFIX;
	}

	@Override
	public String getDisplayText(final FLEFRecord record, final FLEFModel model){
		if(record == null)
			return GUIHelper.EMPTY_TEXT;

		final StringBuilder sb = new StringBuilder();

		String participantText = null;
		final List<FLEFRecord> participants = FLEFRecordHelper.extractRecordsFromOneOfReference(record, EventParticipationReader.TAG_PARTICIPANT, model);
		final FLEFRecord participant = (participants.isEmpty()? null: participants.getFirst());
		if(participant != null){
			final RecordTypeHandler<?> handler = HandlerRegistry.getHandler(participant.getTag());
			participantText = handler.getDisplayText(participant, model);
		}
		sb.append(StringUtils.isNotEmpty(participantText)? participantText: I18N.t("text.event_participation.unknown_participant"));

		final String role = FLEFRecordHelper.getChildValue(record, EventParticipationReader.TAG_ROLE);
		if(StringUtils.isNotEmpty(role))
			sb.append(' ')
				.append(I18N.tf("text.event_participation.as_role", role));

		final String eventRef = FLEFRecordHelper.getChildValue(record, EventParticipationReader.TAG_EVENT);
		if(StringUtils.isNotEmpty(eventRef)){
			final FLEFRecord eventRecord = model.getRecordById(eventRef);
			if(eventRecord != null)
				sb.append(' ')
					.append(I18N.tf("text.event_participation.in_event", EventSummary.describeWithoutParticipants(eventRecord, model)));
		}

		final String id = record.getId();
		if(StringUtils.isNotEmpty(id)){
			if(!sb.isEmpty())
				sb.append(StringUtils.SPACE);
			sb.append('[')
				.append(id)
				.append(']');
		}

		return sb.toString();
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
