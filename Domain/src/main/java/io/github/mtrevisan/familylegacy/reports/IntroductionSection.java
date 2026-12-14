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

import io.github.mtrevisan.familylegacy.events.EventHelper;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.CalendarYears;
import io.github.mtrevisan.familylegacy.io.model.readers.date.TemporalSpan;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.reports.index.ReportFormatters;
import io.github.mtrevisan.reports.ReportSection;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;


/**
 * Builds the introduction section with individual-scoped statistics
 * (lifespan, event count, sources cited, relation counts).
 *
 * <p>The lifespan is exact (year, month, day) when both the birth and the
 * death dates are stored with {@code DatePrecision.EXACT}. When only the
 * years are known, the age is reported with a {@code ~} prefix to signal
 * that it is approximate: a year-only difference can be off by one because
 * month and day are lost.</p>
 *
 * <p>Plural-sensitive lines (age, relation counts) go through
 * {@link io.github.mtrevisan.familylegacy.reports.i18n.ReportLabels} plural helpers, which use ICU4J to select the correct
 * form for the target language.</p>
 */
public final class IntroductionSection implements SectionBuilder{

	private final ReportContext ctx;


	public IntroductionSection(final ReportContext ctx){
		this.ctx = ctx;
	}


	@Override
	public List<ReportSection> build(){
		if(!ctx.config.introduction())
			return List.of();

		final List<ReportSection> out = new ArrayList<>();
		out.add(new ReportSection.Heading(1, ctx.labels.introduction()));
		out.add(new ReportSection.Paragraph(String.format(
			ctx.labels.narrative().introductionBody(),
			"**" + ReportFormatters.escape(ctx.displayText(ctx.root)) + "**")));

		//the statistics (lifespan, events, sources) would say that there is nothing: they are not told of an individual shown with the name only
		if(ctx.isRedacted(ctx.root))
			return out;

		final List<FLEFRecord> events = ctx.index.eventsOf(ctx.root);
		out.add(new ReportSection.Paragraph("**" + ctx.labels.statistics() + "**"));
		out.add(new ReportSection.BulletList(List.of(
			String.format(ctx.labels.sections().lifespan(), lifespanOf(events)),
			String.format(ctx.labels.sections().eventsCount(), ctx.formatInt(events.size())),
			String.format(ctx.labels.sections().sourcesCount(), ctx.formatInt(sourcesCount())),
			ctx.labels.relationsCount(
				ctx.index.parentsOf(ctx.root).size(),
				ctx.index.spousesOf(ctx.root).size(),
				ctx.index.childrenOf(ctx.root).size())
		)));
		return out;
	}


	/**
	 * Builds the lifespan string, e.g. {@code "1926–2018 (91 years)"} when
	 * both dates are full dates, or {@code "1926–2018 (~92 years)"} when
	 * only the years are known.
	 *
	 * <p>The {@code ~} prefix marks the approximate age: the year-only
	 * difference can be off by one because month and day are missing.</p>
	 */
	private String lifespanOf(final List<FLEFRecord> events){
		final FLEFRecord birthEvent = EventHelper.preferredOfType(events, EventReader.ENUM_TYPE_BIRTH, ctx.model);
		final FLEFRecord deathEvent = EventHelper.preferredOfType(events, EventReader.ENUM_TYPE_DEATH, ctx.model);

		//the years are the ones of the calendars the dates were written in (not the Gregorian years of the same days)
		final String birthYear = GenealogicalDateHelper.yearLabel(birthEvent);
		final String deathYear = GenealogicalDateHelper.yearLabel(deathEvent);
		if(birthYear.isEmpty() && deathYear.isEmpty())
			return "—";

		final String span = (!birthYear.isEmpty()? birthYear: "?")
			+ "–"
			+ (!deathYear.isEmpty()? deathYear: "?");

		//the age is the years completed at the death, counted by the anniversaries of the birth in its own calendar; a date that has only the
		//year (or the month) is not a day, and the age is then the range it can be, not a number that is exact
		final TemporalSpan birth = GenealogicalDateHelper.spanOrNull(birthEvent);
		final TemporalSpan death = GenealogicalDateHelper.spanOrNull(deathEvent);
		if(birth != null && death != null && birth.isPoint() && death.isPoint()){
			final int[] age = CalendarYears.age(birth.start(), death.start().jdn(), death.start().lastJdn());
			if(age != null){
				//one number; "~" if the dates are not days and can make another one
				final int years = CalendarYears.age(birth.start(), death.start().jdn(), death.start().jdn())[1];
				return span + " (" + (age[0] == age[1]? StringUtils.EMPTY: "~") + ctx.labels.ageYears(years) + ")";
			}
		}

		return span;
	}


	private int sourcesCount(){
		final List<String> ids = new ArrayList<>();
		SourceCollector.collect(ctx, ids);
		return ids.size();
	}

}
