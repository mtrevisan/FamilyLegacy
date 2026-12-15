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

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.reports.i18n.ReportLabels;
import io.github.mtrevisan.familylegacy.reports.index.RelationIndex;
import io.github.mtrevisan.familylegacy.reports.index.ReportFormatters;
import io.github.mtrevisan.reports.ReportDocument;
import io.github.mtrevisan.reports.ReportSection;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;


/**
 * Generates a single {@link ReportDocument} covering several individuals,
 * one self-contained sub-report per person.
 *
 * <p>Optional opening sections (typically a {@link PedigreeTreeSection})
 * are rendered between the cover and the index of persons, so the reader
 * sees the roster of individuals at a glance before diving into the
 * per-person sub-reports.</p>
 */
public final class MultiPersonReportGenerator{

	private final FLEFModel model;
	private final List<FLEFRecord> persons;
	/** The groups that have a page after the persons. */
	private final List<FLEFRecord> groups;
	private final ReportConfig config;
	private final String title;
	private final List<SectionBuilder> opening;
	/** The numbers of the persons and the direct ancestors, for the reports that have them. */
	private final PersonMarks marks;


	MultiPersonReportGenerator(final FLEFModel model, final List<FLEFRecord> persons,
		final ReportConfig config, final String title){
		this(model, persons, config, title, List.of());
	}


	MultiPersonReportGenerator(final FLEFModel model, final List<FLEFRecord> persons, final ReportConfig config,
			final String title, final List<SectionBuilder> opening){
		this(model, persons, List.of(), config, title, opening, PersonMarks.NONE);
	}

	MultiPersonReportGenerator(final FLEFModel model, final List<FLEFRecord> persons, final ReportConfig config,
			final String title, final List<SectionBuilder> opening, final PersonMarks marks){
		this(model, persons, List.of(), config, title, opening, marks);
	}


	/**
	 * @param groups	The groups that have a page after the one of the persons.
	 */
	MultiPersonReportGenerator(final FLEFModel model, final List<FLEFRecord> persons, final List<FLEFRecord> groups,
			final ReportConfig config, final String title, final List<SectionBuilder> opening){
		this(model, persons, groups, config, title, opening, PersonMarks.NONE);
	}

	MultiPersonReportGenerator(final FLEFModel model, final List<FLEFRecord> persons, final List<FLEFRecord> groups,
			final ReportConfig config, final String title, final List<SectionBuilder> opening, final PersonMarks marks){
		this.model = model;
		this.persons = List.copyOf(persons);
		this.groups = List.copyOf(groups);
		this.config = config;
		this.title = title;
		this.opening = List.copyOf(opening);
		this.marks = marks;
	}


	public ReportDocument generate(){
		return generate(ReportProgressListener.NOOP);
	}


	public ReportDocument generate(final ReportProgressListener listener){
		if(persons.isEmpty() && groups.isEmpty())
			return placeholder();

		//the index is built by a context, so that it hides what the privacy policy hides (the events of a person, ...)
		final ReportContext first = ReportContext.build(model, (persons.isEmpty()? groups.getFirst(): persons.getFirst()), config);
		first.useMarks(marks);
		final RelationIndex sharedIndex = first.index;

		final List<ReportSection> sections = new ArrayList<>(new HeaderSection(first).build());
		sections.add(new ReportSection.Heading(1, first.labels.sections().overview()));
		sections.add(new ReportSection.Paragraph(first.labels.sections().multiPersonCover(persons.size())));

		for(final SectionBuilder b : opening)
			sections.addAll(b.build());

		//who lived when, and who at the same time
		sections.addAll(new LifespanComparisonSection(first, persons.stream().map(FLEFRecord::getId).toList()).build());

		if(config.indexIndividuals()){
			sections.add(new ReportSection.Heading(1, first.labels.sections().indexOfIndividuals()));
			//each person is a link to the chapter of the person, with the years of birth and death
			final TreeText text = new TreeText(first);
			//(the number of the person in the numbering of the report, if it has one, and the years of birth and death, if the report has them)
			final boolean numbered = persons.stream().anyMatch(person -> first.numberOf(person) != null);
			final List<String> headers = new ArrayList<>(3);
			if(numbered)
				headers.add(first.labels.sections().columnNumber());
			headers.add(first.labels.sections().columnIndividual());
			if(config.indexYears())
				headers.add(first.labels.sections().columnYears());
			final List<List<String>> rows = new ArrayList<>(persons.size());
			for(final FLEFRecord person : persons){
				final List<String> row = new ArrayList<>(3);
				if(numbered)
					row.add(ReportFormatters.orEmpty(first.numberOf(person)));
				final String link = "[" + ReportFormatters.escape(first.displayText(person)) + "](@" + person.getId() + "@)";
				row.add(first.isDirectAncestor(person)? "**" + link + "**": link);
				if(config.indexYears())
					row.add(ReportFormatters.orEmpty(text.years(person)));
				rows.add(row);
			}
			sections.add(new ReportSection.Table(headers, rows));
		}

		//the groups have an index of their own, after the one of the persons (the same option decides both)
		if(config.indexIndividuals() && !groups.isEmpty()){
			sections.add(new ReportSection.Heading(1, first.labels.sections().indexOfGroups()));
			final List<List<String>> rows = new ArrayList<>(groups.size());
			for(final FLEFRecord group : groups)
				rows.add(List.of(ReportFormatters.escape(first.displayText(group))));
			sections.add(new ReportSection.Table(List.of(first.labels.sections().columnGroup()), rows));
		}

		// Reserve a small slice for the cover, give the rest to the persons.
		final int coverPercent = 5;
		final int subjectCount = persons.size() + groups.size();
		listener.onProgress(coverPercent, null);

		for(int i = 0; i < persons.size(); i ++){
			if(Thread.currentThread().isInterrupted())
				throw new CancellationException("Report generation cancelled");

			final FLEFRecord person = persons.get(i);
			final ReportContext ctx = first.withRoot(person);
			sections.add(ReportSection.PageBreak.INSTANCE);
			final String number = ctx.numberOf(person);
			sections.add(new ReportSection.Heading(1, (number != null? number + ". ": StringUtils.EMPTY) + ctx.displayText(person)));
			sections.addAll(demoted(new IntroductionSection(ctx).build()));
			sections.addAll(demoted(new IndividualLifeStorySection(ctx).build()));

			listener.onProgress(coverPercent + (int)((100L - coverPercent) * (i + 1) / subjectCount),
				ctx.displayText(person));
		}

		for(int i = 0; i < groups.size(); i ++){
			if(Thread.currentThread().isInterrupted())
				throw new CancellationException("Report generation cancelled");

			final FLEFRecord group = groups.get(i);
			final ReportContext ctx = first.withRoot(group);
			sections.add(ReportSection.PageBreak.INSTANCE);
			sections.add(new ReportSection.Heading(1, ctx.displayText(group)));
			sections.addAll(demoted(new GroupIntroductionSection(ctx).build()));
			sections.addAll(demoted(new GroupStorySection(ctx).build()));

			listener.onProgress(coverPercent + (int)((100L - coverPercent) * (persons.size() + i + 1) / subjectCount), ctx.displayText(group));
		}

		//what the persons and the groups cite together, once: the repositories, the sources, the media, the places and their index (the
		//index of the persons is already above)
		final List<FLEFRecord> subjects = new ArrayList<>(persons);
		subjects.addAll(groups);
		final ReportContext all = ReportContext.buildForSubjects(model, config.withIndexIndividuals(false), sharedIndex, subjects);
		sections.addAll(new RepositorySection(all).build());
		sections.addAll(new SourcesSection(all).build());
		//the media: in the chapters of the persons (so that only the ones of the groups are left here), here, as an appendix, or one on a page
		final MediaPlacement placement = config.mediaPlacement();
		if(placement == MediaPlacement.INLINE){
			if(!groups.isEmpty())
				sections.addAll(new MediaSection(ReportContext.buildForSubjects(model, config.withIndexIndividuals(false), sharedIndex, groups)).build());
		}
		else if(placement != MediaPlacement.APPENDIX)
			sections.addAll(new MediaSection(all).build());
		sections.addAll(new PlacesSection(all).build());
		sections.addAll(new IndexSection(all).build());
		if(placement == MediaPlacement.APPENDIX)
			sections.addAll(new MediaSection(all, true).build());

		return new ReportDocument(title, null, sections, first.labels.language().locale().toLanguageTag(),
			first.labels.sections().contents());
	}


	/**
	 * The sections of a person (or of a group) one level down: the person is a chapter of the report, and what is told about the
	 * person (the introduction, the life, the relationships, ...) is a section of that chapter, not a chapter on its own.
	 */
	private static List<ReportSection> demoted(final List<ReportSection> sections){
		final List<ReportSection> out = new ArrayList<>(sections.size());
		for(final ReportSection section : sections)
			out.add(section instanceof ReportSection.Heading(int level, String text)
				? new ReportSection.Heading(Math.min(6, level + 1), text): section);
		return out;
	}


	private ReportDocument placeholder(){
		final List<ReportSection> sections = new ArrayList<>();
		sections.add(new ReportSection.Heading(1, title));
		final ReportLabels labels = new ReportLabels(config.language(), config.dateFormat());
		sections.add(new ReportSection.Paragraph(labels.narrative().noIndividualAvailable()));
		return new ReportDocument(title, null, sections, labels.language().locale().toLanguageTag(), labels.sections().contents());
	}

}
