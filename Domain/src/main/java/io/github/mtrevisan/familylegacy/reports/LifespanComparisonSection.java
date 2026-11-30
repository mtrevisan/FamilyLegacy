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

import io.github.mtrevisan.familylegacy.groups.LifespanComparisonBuilder;
import io.github.mtrevisan.familylegacy.io.model.readers.date.TemporalSpan;
import io.github.mtrevisan.familylegacy.reports.index.ReportFormatters;
import io.github.mtrevisan.familylegacy.temporal.TemporalEntry;
import io.github.mtrevisan.familylegacy.temporal.TemporalProjectionModel;
import io.github.mtrevisan.familylegacy.temporal.TemporalRow;
import io.github.mtrevisan.familylegacy.temporal.TemporalTrack;
import io.github.mtrevisan.familylegacy.temporal.TemporalTrackType;
import io.github.mtrevisan.reports.ReportSection;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;


/**
 * The comparison of the lifespans of several individuals, as a table: for each one the birth and the death, the years lived and how many
 * of the others lived at the same time, the earliest born first. It is the table of what the lifespan comparison of the Historical
 * Timeline draws.
 * <p>
 * It is emitted only when {@code config.lifespanComparison()} is on and at least two of the individuals have a known life.
 * </p>
 */
public final class LifespanComparisonSection implements SectionBuilder{

	private static final String SEPARATOR = " – ";
	private static final String UNKNOWN = "?";
	private static final double DAYS_PER_YEAR = 365.2425;


	private final ReportContext ctx;
	private final List<String> individualIds;


	/**
	 * @param ctx	The context of the report.
	 * @param individualIds	The identifiers of the individuals to compare.
	 */
	public LifespanComparisonSection(final ReportContext ctx, final List<String> individualIds){
		this.ctx = ctx;
		this.individualIds = List.copyOf(individualIds);
	}


	@Override
	public List<ReportSection> build(){
		if(!ctx.config.lifespanComparison() || individualIds.size() < 2)
			return List.of();

		final TemporalProjectionModel model = LifespanComparisonBuilder.build(ctx.model, individualIds,
			new LifespanComparisonBuilder.Options(true, false, false, false));
		final List<TemporalRow> rows = new ArrayList<>(model.rows().size());
		final List<TemporalSpan> spans = new ArrayList<>(model.rows().size());
		final List<String> lives = new ArrayList<>(model.rows().size());
		for(final TemporalRow row : model.rows()){
			final TemporalTrack track = row.findTrack(TemporalTrackType.LIFESPAN);
			if(track == null || track.isEmpty())
				continue;

			final TemporalEntry bar = track.entries().getFirst();
			rows.add(row);
			spans.add(bar.span());
			lives.add(bar.label());
		}
		if(rows.size() < 2)
			return List.of();

		final List<List<String>> table = new ArrayList<>(rows.size());
		for(int i = 0; i < rows.size(); i ++){
			final TemporalSpan span = spans.get(i);
			final String birth = StringUtils.substringBefore(lives.get(i), SEPARATOR);
			final String death = (lives.get(i).contains(SEPARATOR)? StringUtils.substringAfter(lives.get(i), SEPARATOR): UNKNOWN);
			final long years = (long)((span.maxJdn() - span.minJdn()) / DAYS_PER_YEAR);
			//with no death known the life goes to the latest date known: at least that many years
			final String lived = (UNKNOWN.equals(death)? "≥ " + years: String.valueOf(years));
			int contemporaries = 0;
			for(int j = 0; j < rows.size(); j ++)
				if(j != i && spans.get(j).minJdn() <= span.maxJdn() && span.minJdn() <= spans.get(j).maxJdn())
					contemporaries ++;
			table.add(List.of(
				ReportFormatters.escape(ctx.displayText(rows.get(i).entity().record())),
				ReportFormatters.escape(birth),
				ReportFormatters.escape(death),
				lived,
				String.valueOf(contemporaries)));
		}

		final List<ReportSection> out = new ArrayList<>(2);
		out.add(new ReportSection.Heading(1, ctx.labels.sections().lifespanComparison()));
		out.add(new ReportSection.Table(
			List.of(ctx.labels.sections().person(), ctx.labels.sections().lifespanBorn(), ctx.labels.sections().lifespanDied(),
				ctx.labels.sections().lifespanYears(), ctx.labels.sections().lifespanContemporaries()),
			table));
		return out;
	}

}
