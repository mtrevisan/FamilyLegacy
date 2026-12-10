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
package io.github.mtrevisan.familylegacy.io.merger;

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import org.apache.commons.lang3.StringUtils;


/** The FLEF text that the tests of the merge and of the join of files build their files from. */
final class FlefFixtures{

	static final String HEADER = """
		header {
			protocol {
				name Family LEgacy Format
				version 0.2.0
			}
			date 2026-01-01T00:00:00Z
		}
		""";


	private FlefFixtures(){}


	static FLEFModel parse(final String records){
		return new FLEFParser().parse(HEADER + records);
	}

	static String person(final String id, final String given, final String family, final String sex){
		return "individual " + id + " {\n"
			+ "\tname {\n"
			+ "\t\tpart {\n\t\t\ttype given\n\t\t\tvalue " + given + "\n\t\t}\n"
			+ "\t\tpart {\n\t\t\ttype family\n\t\t\tvalue " + family + "\n\t\t}\n"
			+ "\t}\n"
			+ "\tsex " + sex + StringUtils.LF
			+ "\taudit.creation.date 2020-01-01T00:00:00Z\n"
			+ "}\n";
	}

	static String birth(final String eventId, final String participationId, final String individualId, final String date,
			final String placeId){
		return event(eventId, participationId, individualId, EventReader.ENUM_TYPE_BIRTH, date, placeId);
	}

	static String death(final String eventId, final String participationId, final String individualId, final String date){
		return event(eventId, participationId, individualId, "death", date, null);
	}

	static String event(final String eventId, final String participationId, final String individualId, final String type,
			final String date, final String placeId){
		return "event " + eventId + " {\n"
			+ "\ttype " + type + StringUtils.LF
			+ "\tdate.value.point {\n\t\tvalue.full_date " + date + "\n\t\tcalendar gregorian\n\t}\n"
			+ (placeId != null? "\tplace.place " + placeId + StringUtils.LF: StringUtils.EMPTY)
			+ "\taudit.creation.date 2020-01-01T00:00:00Z\n"
			+ "}\n"
			+ "event_participation " + participationId + " {\n"
			+ "\tparticipant.individual " + individualId + StringUtils.LF
			+ "\tevent " + eventId + StringUtils.LF
			+ "\trole principal\n"
			+ "\taudit.creation.date 2020-01-01T00:00:00Z\n"
			+ "}\n";
	}

	static String child(final String id, final String childId, final String parentId){
		return "relationship " + id + " {\n"
			+ "\tsubject.individual " + childId + StringUtils.LF
			+ "\ttarget.individual " + parentId + StringUtils.LF
			+ "\ttype biological_child\n"
			+ "\taudit.creation.date 2020-01-01T00:00:00Z\n"
			+ "}\n";
	}

	static String place(final String id, final String name){
		return "place " + id + " {\n"
			+ "\tname.value " + name + StringUtils.LF
			+ "\ttype city\n"
			+ "\taudit.creation.date 2020-01-01T00:00:00Z\n"
			+ "}\n";
	}

}
