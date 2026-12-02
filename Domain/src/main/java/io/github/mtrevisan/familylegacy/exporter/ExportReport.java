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
package io.github.mtrevisan.familylegacy.exporter;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;


/**
 * What an export wrote and what it could not: the count of the records of each category, written against the ones the model has, and the
 * warnings of what was written in another form or left out. It makes the loss of information visible.
 */
public final class ExportReport{

	/** The tags of the data that FLEF has and the formats of the exchange have not: counted in the records that are written. */
	private static final Set<String> QUALIFIER_TAGS = Set.of("confidence", "evidence", "stance");


	/** What a category is in the report. */
	public record Line(ExportCategory category, int exported, int total, boolean excluded){

		/** @return	The percent of the records written (100 if there are none). */
		public int percent(){
			return (total == 0? 100: (int)((100L * exported) / total));
		}

		public boolean isUnsupported(){
			return !category.isSupported();
		}

	}


	private final Map<ExportCategory, int[]> counts = new EnumMap<>(ExportCategory.class);
	private final Set<ExportCategory> excluded = EnumSet.noneOf(ExportCategory.class);
	private final List<String> warnings = new ArrayList<>();
	private int omittedRecords;
	private int omittedNodes;
	private int qualifiers;


	/** @param model	The model that is written: its records give the totals. */
	public ExportReport(final FLEFModel model){
		for(final ExportCategory category : ExportCategory.values())
			counts.put(category, new int[]{0, (category.recordType() != null? model.getRecordsByType(category.recordType()).size(): 0)});
		for(final FLEFRecord record : model.getRecords())
			qualifiers += countQualifiers(record);
	}


	private static int countQualifiers(final FLEFRecord node){
		int count = (QUALIFIER_TAGS.contains(node.getTag())? 1: 0);
		for(final FLEFRecord child : node.getChildren())
			count += countQualifiers(child);
		return count;
	}


	/** Tells that records of a category were written. */
	public synchronized void exported(final ExportCategory category, final int count){
		counts.get(category)[0] += count;
	}

	/** Sets the number of records of a category, for the ones that are not in the model (the families). */
	public synchronized void total(final ExportCategory category, final int total){
		counts.get(category)[1] = total;
	}

	/** Tells that a category was left out because the user chose so (the media, the sources). */
	public synchronized void exclude(final ExportCategory category){
		excluded.add(category);
	}

	/** Adds a warning: something written in another form, or left out. */
	public synchronized void warn(final String message){
		if(!warnings.contains(message))
			warnings.add(message);
	}

	/** Tells what the privacy policy left out before the export. */
	public synchronized void omittedByPrivacy(final int records, final int nodes){
		omittedRecords = records;
		omittedNodes = nodes;
	}

	public synchronized List<String> warnings(){
		return List.copyOf(warnings);
	}

	/** @return	One line for each category that has records (the supported ones and the unsupported ones), in the order of the categories. */
	public synchronized List<Line> lines(){
		final List<Line> lines = new ArrayList<>();
		for(final ExportCategory category : ExportCategory.values()){
			final int[] count = counts.get(category);
			if(count[1] > 0 || (count[0] > 0 && category.isSupported()))
				lines.add(new Line(category, count[0], count[1], excluded.contains(category)));
		}
		return lines;
	}

	public synchronized Line line(final ExportCategory category){
		final int[] count = counts.get(category);
		return new Line(category, count[0], count[1], excluded.contains(category));
	}

	/** @return	The summary: a line for each category, and the warnings. */
	public synchronized String text(){
		final StringBuilder sb = new StringBuilder();
		sb.append(I18N.t("export.summary.title")).append(StringUtils.LF).append(StringUtils.LF);
		boolean unsupportedStarted = false;
		for(final Line line : lines()){
			if(line.isUnsupported() && !unsupportedStarted){
				sb.append(StringUtils.LF);
				unsupportedStarted = true;
			}
			sb.append(I18N.t(line.category().labelKey())).append(": ");
			if(line.isUnsupported())
				sb.append(I18N.tf("export.summary.unsupported", line.total()));
			else if(line.excluded())
				sb.append(I18N.t("export.summary.excluded"));
			else
				sb.append(line.percent()).append('%');
			sb.append(StringUtils.LF);
		}

		final List<String> notes = new ArrayList<>();
		if(omittedRecords > 0 || omittedNodes > 0)
			notes.add(I18N.tf("export.summary.privacy", omittedRecords, omittedNodes));
		if(qualifiers > 0)
			notes.add(I18N.tf("export.summary.qualifiers", qualifiers));
		notes.addAll(warnings);
		if(!notes.isEmpty()){
			sb.append(StringUtils.LF);
			for(final String note : notes)
				sb.append("- ").append(note).append(StringUtils.LF);
		}
		return sb.toString();
	}

}
