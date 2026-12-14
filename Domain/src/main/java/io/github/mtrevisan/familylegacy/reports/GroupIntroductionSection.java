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

import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.reports.index.ReportFormatters;
import io.github.mtrevisan.reports.ReportSection;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;


/**
 * Builds the introduction for a group report. Mirrors
 * {@link IntroductionSection} but with statistics that make sense for a
 * group: number of members, subgroups, attributes, events and cited sources.
 *
 * <p>Emitted only when {@code config.introduction()} is enabled.</p>
 */
public final class GroupIntroductionSection implements SectionBuilder{

	private static final String TYPE_FOUNDING = "founding";
	private static final String TYPE_DISSOLVED = "dissolved";


	private final ReportContext ctx;


	public GroupIntroductionSection(final ReportContext ctx){
		this.ctx = ctx;
	}


	@Override
	public List<ReportSection> build(){
		if(!ctx.config.introduction())
			return List.of();

		final List<ReportSection> out = new ArrayList<>();
		out.add(new ReportSection.Heading(1, ctx.labels.introduction()));
		out.add(new ReportSection.Paragraph(String.format(
			ctx.labels.narrative().groupIntroductionBody(),
			"**" + ReportFormatters.escape(ctx.displayText(ctx.root)) + "**")));

		final List<FLEFRecord> events = ctx.index.eventsOfGroup(ctx.root);

		out.add(new ReportSection.Paragraph("**" + ctx.labels.statistics() + "**"));
		out.add(new ReportSection.BulletList(List.of(
			String.format(ctx.labels.narrative().groupLifespan(), groupLifespanOf(events)),
			String.format(ctx.labels.sections().eventsCount(), ctx.formatInt(events.size())),
			String.format(ctx.labels.sections().sourcesCount(), ctx.formatInt(sourcesCount())),
			ctx.labels.narrative().groupCounts(
				ctx.index.membersOf(ctx.root).size(),
				ctx.index.childGroupsOf(ctx.root).size(),
				ctx.index.attributesOfGroup(ctx.root).size())
		)));
		return out;
	}


	private String groupLifespanOf(final List<FLEFRecord> events){
		String fromYear = null;
		String toYear = null;
		long fromJdn = Long.MAX_VALUE;

		for(final FLEFRecord evt : events){
			final String t = FLEFRecordHelper.getChildValue(evt, EventReader.TAG_TYPE);
			if(t == null)
				continue;
			if(GenealogicalDateHelper.spanOrNull(evt) == null)
				continue;
			final String y = GenealogicalDateHelper.yearLabel(evt);
			final long jdn = GenealogicalDateHelper.jdnOrMax(evt);
			final String type = t.toLowerCase(Locale.ROOT);
			//the group starts with its founding or with the marriage, and ends with its dissolution or with a divorce
			if(TYPE_FOUNDING.equals(type) || EventReader.ENUM_TYPE_MARRIAGE.equals(type)){
				if(jdn < fromJdn){
					fromJdn = jdn;
					fromYear = y;
				}
			}
			else if(TYPE_DISSOLVED.equals(type) || Arrays.asList(EventReader.DIVORCE_TYPES).contains(type))
				toYear = y;
		}

		if(fromYear == null && toYear == null)
			return "—";

		final String span = (fromYear != null? fromYear: "?")
			+ "–"
			+ (toYear != null? toYear: "?");
		return span;
	}


	private int sourcesCount(){
		final List<String> ids = new ArrayList<>();
		SourceCollector.collectForGroup(ctx, ids);
		return ids.size();
	}

}
