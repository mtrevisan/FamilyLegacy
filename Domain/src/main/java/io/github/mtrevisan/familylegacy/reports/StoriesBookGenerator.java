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
import io.github.mtrevisan.familylegacy.io.model.RecordAddress;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.GroupReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NoteReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.NormalizedDate;
import io.github.mtrevisan.familylegacy.io.model.readers.date.TemporalSpan;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.reports.i18n.ReportLabels;
import io.github.mtrevisan.familylegacy.reports.index.ReportFormatters;
import io.github.mtrevisan.familylegacy.temporal.PlaceHistory;
import io.github.mtrevisan.reports.ReportDocument;
import io.github.mtrevisan.reports.ReportSection;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CancellationException;


/**
 * Generates the "Stories Book" of the whole file: the stories (the notes of kind <em>story</em>) written in any record, one chapter each,
 * in the order of the events they speak of (the earliest linked event first; the stories that link to no dated event follow, by title).
 * <p>
 * Under each story a list tells the facts it is based on (the events and the attributes it links to with a {@code flef:} link, see
 * {@link StoryDraft}), and at the end an index of the individuals, groups and places the stories speak of says in which stories they are.
 * The notes, the research notes and the sources are not part of it: it is the narrative of the file.
 * </p>
 * <p>
 * With a subject (an individual, a group, a place, an event or a source) the book has only the stories that are about it: written in it or
 * linking to it, and, for an individual or a group, written in or linking to one of its events or attributes.
 * </p>
 * <p>
 * The records the privacy policy of the report hides are left out.
 * </p>
 */
public final class StoriesBookGenerator{

	/** A story with where it is written, and what it speaks of. */
	private record Entry(FLEFRecord story, FLEFRecord owner, List<FLEFRecord> linked, NormalizedDate date, String title, String generated){}


	private final FLEFModel model;
	/** What the stories are about; {@code null} for all of them. */
	private final FLEFRecord subject;
	private final ReportConfig config;


	public StoriesBookGenerator(final FLEFModel model, final ReportConfig config){
		this(model, null, config);
	}

	/** @param subject	The record the stories must be about, {@code null} for all the stories of the file. */
	public StoriesBookGenerator(final FLEFModel model, final FLEFRecord subject, final ReportConfig config){
		this.model = model;
		this.subject = subject;
		//(the citations of a story are the ones of the bibliography: they are not part of this book)
		this.config = config.with(ReportOption.SOURCES, false);
	}


	public ReportDocument generate(){
		return generate(ReportProgressListener.NOOP);
	}

	public ReportDocument generate(final ReportProgressListener listener){
		final ReportLabels labels = new ReportLabels(config.language(), config.dateFormat());
		final String title = labels.sections().storiesBookTitle();
		final String language = labels.language().locale().toLanguageTag();

		final List<FLEFRecord> all = model.getRecords();
		if(all.isEmpty())
			return new ReportDocument(title, null, List.of(new ReportSection.Heading(1, title),
				new ReportSection.Paragraph(labels.sections().storiesBookNothing())), language, labels.sections().contents());

		final ReportContext ctx = ReportContext.build(model, (subject != null? subject: all.getFirst()), config);
		listener.onProgress(5, null);

		final List<Entry> entries = entries(ctx);
		listener.onProgress(40, null);

		final List<ReportSection> sections = new ArrayList<>(new HeaderSection(ctx).build());
		sections.add(new ReportSection.Heading(1, title));
		final String about = (subject != null? ReportFormatters.escape(ctx.displayText(subject)): null);
		if(entries.isEmpty())
			sections.add(new ReportSection.Paragraph(about != null
				? String.format(ctx.labels.sections().storiesBookNothingAbout(), about): ctx.labels.sections().storiesBookNothing()));
		else{
			sections.add(new ReportSection.Paragraph(about != null
				? String.format(ctx.labels.sections().storiesBookIntroAbout(), about, ctx.formatInt(entries.size()))
				: String.format(ctx.labels.sections().storiesBookIntro(), ctx.formatInt(entries.size()))));
			int done = 0;
			for(final Entry entry : entries){
				if(Thread.currentThread().isInterrupted())
					throw new CancellationException("Report generation cancelled");

				sections.add(ReportSection.PageBreak.INSTANCE);
				if(entry.generated() == null)
					sections.addAll(ctx.citations().storyChapter(entry.story(), entry.title()));
				else{
					sections.add(new ReportSection.Heading(1, entry.title()));
					sections.add(new ReportSection.Paragraph("*" + ctx.labels.sections().storiesBookGenerated() + "*"));
					sections.add(new ReportSection.Paragraph(entry.generated()));
				}
				sections.addAll(basedOn(ctx, entry));
				listener.onProgress(40 + 55 * ++ done / entries.size(), null);
			}
			sections.addAll(index(ctx, entries));
		}
		listener.onProgress(100, null);

		return new ReportDocument(title, null, sections, language, ctx.labels.sections().contents());
	}


	/** @return	The visible stories of the file, in the order of the book. */
	private List<Entry> entries(final ReportContext ctx){
		final List<Entry> entries = new ArrayList<>();
		for(final FLEFRecord record : model.getRecords())
			if(ctx.isVisible(record))
				collect(ctx, record, record, entries);

		if(subject != null){
			final Set<String> about = aboutIds(ctx);
			entries.removeIf(entry -> !about.contains(entry.owner().getId())
				&& entry.linked().stream().noneMatch(record -> about.contains(record.getId())));
		}
		if(config.generatedStories())
			addGenerated(ctx, entries);
		entries.sort(Comparator.comparing(Entry::date, Comparator.nullsLast(Comparator.naturalOrder()))
			.thenComparing(Entry::title, ReportCollation.of(ctx.labels.language().locale())));
		return entries;
	}

	/**
	 * Adds, for each individual, group and place (the subject, if there is one) that has no story of its own, a story written on the spot from
	 * the facts of the file: the sentences of the report of an individual ({@link IndividualNarrator}) or of a group ({@link GroupNarrator}),
	 * the lines of the history of a place ({@link PlaceHistory}). It is told only if something in it comes from a record of the file (an event,
	 * an attribute, a relationship), so that there is something to tell.
	 */
	private void addGenerated(final ReportContext ctx, final List<Entry> entries){
		final Set<String> withStory = new LinkedHashSet<>();
		for(final Entry entry : entries)
			withStory.add(entry.owner().getId());

		final List<FLEFRecord> candidates = (subject != null? List.of(subject): new ArrayList<>());
		if(subject == null)
			for(final String type : List.of(IndividualReader.TYPE, GroupReader.TYPE, PlaceReader.TYPE))
				candidates.addAll(model.getRecordsByType(type));

		final IndividualNarrator individuals = new IndividualNarrator(ctx.model, ctx.index, ctx.labels, ctx::narrativeName,
			person -> ctx.mention(person, false));
		final GroupNarrator groups = new GroupNarrator(ctx.model, ctx.index, ctx.labels);
		for(final FLEFRecord record : candidates){
			if(withStory.contains(record.getId()) || !ctx.isVisible(record) || ctx.isRedacted(record))
				continue;

			final Entry entry;
			if(IndividualReader.isOfType(record))
				entry = generated(ctx, record, individuals.narrateFacts(record));
			else if(GroupReader.isOfType(record))
				entry = generated(ctx, record, groups.narrateFacts(record));
			else if(PlaceReader.isOfType(record))
				entry = generatedPlace(ctx, record);
			else
				entry = null;
			if(entry != null)
				entries.add(entry);
		}
	}

	/** @return	The story of an individual or a group from its sentences, {@code null} if none comes from a record of the file. */
	private static Entry generated(final ReportContext ctx, final FLEFRecord record, final List<IndividualNarrator.Fact> facts){
		final List<String> sentences = new ArrayList<>();
		final List<FLEFRecord> sources = new ArrayList<>();
		for(final IndividualNarrator.Fact fact : facts){
			//(the variants of the name are not narrative)
			if(fact.source() == null && fact.text().startsWith("*"))
				continue;

			sentences.add(fact.text());
			if(fact.source() != null && ctx.isVisible(fact.source()))
				sources.add(fact.source());
		}
		if(sources.isEmpty())
			return null;

		return new Entry(null, record, sources, earliest(record, sources), ReportFormatters.escape(ctx.displayText(record)),
			String.join(StringUtils.SPACE, sentences));
	}

	/**
	 * @return	The story of a place from the lines of its history (what became of its jurisdiction, what happened there, who lived there), one
	 * 	sentence each in the order of the dates; for the place of the subject, the places inside it count too. {@code null} if there is none.
	 */
	private Entry generatedPlace(final ReportContext ctx, final FLEFRecord place){
		final PlaceHistory.Result history = PlaceHistory.build(ctx.model, place.getId(), subject != null);
		final List<String> sentences = new ArrayList<>();
		final List<FLEFRecord> sources = new ArrayList<>();
		NormalizedDate date = null;
		for(final PlaceHistory.Item item : history.items()){
			final StringBuilder sentence = new StringBuilder();
			if(!item.date().isEmpty())
				sentence.append(item.date()).append(": ");
			sentence.append(StringUtils.capitalize(item.label()));
			if(!item.detail().isEmpty())
				sentence.append(" (").append(item.detail()).append(')');
			if(!item.place().isEmpty())
				sentence.append(", ").append(item.place());
			if(!item.people().isEmpty())
				sentence.append(" — ").append(item.people());
			sentences.add(sentence.append('.').toString());
			if(item.record() != null)
				sources.add(item.record());

			final NormalizedDate start = (item.isDated()? item.span().start(): null);
			if(start != null && (date == null || start.compareTo(date) < 0))
				date = start;
		}
		if(sources.isEmpty())
			return null;

		return new Entry(null, place, sources, date, ReportFormatters.escape(ctx.displayText(place)), String.join(StringUtils.SPACE, sentences));
	}

	/** @return	The identifiers of the subject and, for an individual or a group, of its events and attributes. */
	private Set<String> aboutIds(final ReportContext ctx){
		final Set<String> ids = new LinkedHashSet<>();
		ids.add(subject.getId());
		final List<FLEFRecord> parts = new ArrayList<>();
		if(IndividualReader.isOfType(subject)){
			parts.addAll(ctx.index.eventsOf(subject));
			parts.addAll(ctx.index.attributesOf(subject));
		}
		else if(GroupReader.isOfType(subject)){
			parts.addAll(ctx.index.eventsOfGroup(subject));
			parts.addAll(ctx.index.attributesOfGroup(subject));
		}
		for(final FLEFRecord part : parts)
			ids.add(part.getId());
		return ids;
	}

	private void collect(final ReportContext ctx, final FLEFRecord node, final FLEFRecord owner, final List<Entry> entries){
		for(final FLEFRecord child : node.getChildren()){
			if(NoteReader.TYPE.equalsIgnoreCase(child.getTag()) && NoteReader.isStory(child) && ctx.isVisible(child)){
				final List<FLEFRecord> linked = new ArrayList<>();
				for(final String id : RecordAddress.links(NoteReader.extractText(child))){
					final FLEFRecord record = model.getRecordById(id);
					if(ctx.isVisible(record))
						linked.add(record);
				}
				final String noteTitle = ReportFormatters.noteTitle(child);
				entries.add(new Entry(child, owner, linked, earliest(owner, linked),
					(noteTitle != null? noteTitle: ReportFormatters.escape(ctx.displayText(owner))), null));
			}
			collect(ctx, child, owner, entries);
		}
	}

	/** @return	The start of the earliest event among the ones the story is written in and links to, {@code null} if none has a date. */
	private static NormalizedDate earliest(final FLEFRecord owner, final List<FLEFRecord> linked){
		NormalizedDate earliest = null;
		final List<FLEFRecord> events = new ArrayList<>(linked);
		events.add(owner);
		for(final FLEFRecord record : events){
			if(!EventReader.isOfType(record))
				continue;

			final TemporalSpan span = DateReader.extractTemporalSpan(FLEFRecordHelper.findChild(record, EventReader.TAG_DATE));
			final NormalizedDate start = (span != null? span.start(): null);
			if(start != null && (earliest == null || start.compareTo(earliest) < 0))
				earliest = start;
		}
		return earliest;
	}

	/** @return	The facts the story is based on: the events and the attributes it links to, each with its date and place. */
	private static List<ReportSection> basedOn(final ReportContext ctx, final Entry entry){
		final List<String> items = new ArrayList<>();
		final Set<String> seen = new LinkedHashSet<>();
		for(final FLEFRecord record : entry.linked()){
			if(!seen.add(record.getId()))
				continue;

			if(EventReader.isOfType(record)){
				final String type = FLEFRecordHelper.getChildValue(record, EventReader.TAG_TYPE);
				final List<String> details = new ArrayList<>();
				final String date = ctx.labels.dateText(record);
				if(StringUtils.isNotEmpty(date))
					details.add(date);
				final String place = PlaceCitationReader.extractPlace(record, ctx.model);
				if(StringUtils.isNotBlank(place))
					details.add(place);
				items.add(ReportFormatters.escape(StringUtils.defaultIfBlank(ctx.labels.enumValue("enum.event.type", type), ctx.labels.sections().eventGeneric()))
					+ (details.isEmpty()? StringUtils.EMPTY: " — " + ReportFormatters.escape(String.join(", ", details))));
			}
			else if(IndividualAttributeReader.isOfType(record)){
				final String type = FLEFRecordHelper.getChildValue(record, IndividualAttributeReader.TAG_TYPE);
				final String value = FLEFRecordHelper.getChildValue(record, IndividualAttributeReader.TAG_VALUE);
				items.add(ReportFormatters.escape(StringUtils.defaultString(ctx.labels.enumValue("enum.individual_attribute.type", type)))
					+ (StringUtils.isNotBlank(value)? ": " + ReportFormatters.escape(value): StringUtils.EMPTY));
			}
		}
		if(items.isEmpty())
			return List.of();

		return List.of(new ReportSection.Heading(2, ctx.labels.sections().storiesBookBasedOn()), new ReportSection.BulletList(items));
	}

	/** @return	The index of the individuals, the groups and the places the stories speak of (or are written in), with the stories they are in. */
	private static List<ReportSection> index(final ReportContext ctx, final List<Entry> entries){
		final Map<String, Set<String>> individuals = new TreeMap<>(ReportCollation.of(ctx.labels.language().locale()));
		final Map<String, Set<String>> places = new TreeMap<>(ReportCollation.of(ctx.labels.language().locale()));
		for(final Entry entry : entries){
			final List<FLEFRecord> subjects = new ArrayList<>(entry.linked());
			subjects.add(entry.owner());
			for(final FLEFRecord subject : subjects){
				final Map<String, Set<String>> target = (IndividualReader.isOfType(subject) || GroupReader.isOfType(subject)? individuals
					: (PlaceReader.isOfType(subject)? places: null));
				if(target != null)
					target.computeIfAbsent(ReportFormatters.escape(ctx.displayText(subject)), k -> new LinkedHashSet<>())
						.add(entry.title());
			}
		}

		final List<ReportSection> out = new ArrayList<>();
		addIndex(out, ctx.labels.sections().indexOfIndividuals(), individuals);
		addIndex(out, ctx.labels.sections().indexOfPlaces(), places);
		return out;
	}

	private static void addIndex(final List<ReportSection> out, final String heading, final Map<String, Set<String>> index){
		if(index.isEmpty())
			return;

		final List<String> items = new ArrayList<>(index.size());
		for(final Map.Entry<String, Set<String>> entry : index.entrySet())
			items.add(entry.getKey() + " — " + String.join("; ", entry.getValue()));
		out.add(new ReportSection.Heading(1, heading));
		out.add(new ReportSection.BulletList(items));
	}

}
