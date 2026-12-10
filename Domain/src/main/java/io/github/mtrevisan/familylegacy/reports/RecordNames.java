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
package io.github.mtrevisan.familylegacy.reports;

import io.github.mtrevisan.familylegacy.io.model.readers.NameReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.reports.index.ReportFormatters;
import org.apache.commons.lang3.StringUtils;

import java.util.List;


/** The names of a record (a place, a repository) as the reports show them: which one is the main one, and how the others are listed. */
final class RecordNames{

	private RecordNames(){}


	/**
	 * @param record	The record.
	 * @param nameTag	The tag of the names of the record.
	 * @return	The official name if there is one, otherwise the first name that has a value ({@code null} if none).
	 */
	static FLEFRecord primaryNode(final FLEFRecord record, final String nameTag){
		final List<FLEFRecord> names = FLEFRecordHelper.findChildren(record, nameTag);
		for(final FLEFRecord n : names){
			final String type = FLEFRecordHelper.getChildValue(n, NameReader.TAG_TYPE);
			if(NameReader.ENUM_TYPE_OFFICIAL.equalsIgnoreCase(type) && hasValue(n))
				return n;
		}
		for(final FLEFRecord n : names)
			if(hasValue(n))
				return n;
		return null;
	}

	/** @return	The text of the name node, or the identifier of the record if the node has none. */
	static String value(final FLEFRecord nameNode, final FLEFRecord record){
		if(nameNode != null){
			final String v = FLEFRecordHelper.getChildValue(nameNode, NameReader.TAG_VALUE);
			if(v != null && !v.isBlank())
				return v.trim();
		}
		return ReportFormatters.orEmpty(record.getId());
	}

	/** @return	The main name of the record, or its identifier if it has no name. */
	static String primary(final FLEFRecord record, final String nameTag){
		return value(primaryNode(record, nameTag), record);
	}

	/** @return	A line of the list of the other names: {@code **Name (type):** value — *locale*}. */
	static String line(final ReportContext ctx, final String type, final String value, final String locale){
		final StringBuilder line = new StringBuilder();
		line.append("**").append(ctx.labels.sections().name());
		if(type != null && !type.isBlank())
			line.append(StringUtils.SPACE)
				.append('(')
				.append(ReportFormatters.escape(type))
				.append(')');
		line.append(":** ")
			.append(ReportFormatters.escape(ReportFormatters.orEmpty(value)));
		if(locale != null && !locale.isBlank())
			line.append(" — *")
				.append(ReportFormatters.escape(locale))
				.append('*');
		return line.toString();
	}

	private static boolean hasValue(final FLEFRecord nameNode){
		final String v = FLEFRecordHelper.getChildValue(nameNode, NameReader.TAG_VALUE);
		return (v != null && !v.isBlank());
	}

}
