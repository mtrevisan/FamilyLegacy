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
import io.github.mtrevisan.familylegacy.reports.index.ReportFormatters;
import io.github.mtrevisan.familylegacy.social.FanEntry;
import io.github.mtrevisan.familylegacy.social.FanResult;
import io.github.mtrevisan.familylegacy.social.FanService;
import io.github.mtrevisan.reports.ReportDocument;
import io.github.mtrevisan.reports.ReportSection;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CancellationException;


/**
 * Generates the "FAN network" report of an individual: the people who appear with the subject in the same events (witnesses,
 * godparents, midwives, neighbours, associates, ...: Friends, Associates, Neighbors), the strongest link first and the relatives
 * after the others, each one with the kinship, the roles of the two, the number of shared events, the period and the places.
 * <p>
 * The people are those of the FAN table of the dossier (see {@link FanService}); the ones the privacy policy of the report hides are
 * not listed.
 * </p>
 */
public final class FanReportGenerator{

	private static final String SEPARATOR = " / ";


	private final FLEFModel model;
	private final FLEFRecord root;
	private final ReportConfig config;


	public FanReportGenerator(final FLEFModel model, final FLEFRecord root, final ReportConfig config){
		this.model = Objects.requireNonNull(model, "model");
		this.root = Objects.requireNonNull(root, "root");
		this.config = Objects.requireNonNull(config, "config");
	}


	public ReportDocument generate(){
		return generate(ReportProgressListener.NOOP);
	}

	public ReportDocument generate(final ReportProgressListener listener){
		final ReportContext ctx = ReportContext.build(model, root, config);
		final ReportLabels labels = ctx.labels;
		final String title = labels.sections().fanTitle();
		final String language = labels.language().locale()
			.toLanguageTag();

		final List<ReportSection> sections = new ArrayList<>(new HeaderSection(ctx).build());
		sections.add(new ReportSection.Heading(1, labels.sections().overview()));
		listener.onProgress(10, null);

		final FanResult fan = new FanService(model).build(root.getId());
		listener.onProgress(60, null);

		final List<List<String>> rows = new ArrayList<>();
		for(final FanEntry entry : fan.entries()){
			if(Thread.currentThread().isInterrupted())
				throw new CancellationException("Report generation cancelled");

			final FLEFRecord person = model.getRecordById(entry.personId());
			//(an entry whose record is not in the file is left out, not a reason to lose the whole report)
			if(person == null || !ctx.isVisible(person))
				continue;

			rows.add(row(ctx, person, entry));
		}
		listener.onProgress(90, null);

		if(rows.isEmpty())
			sections.add(new ReportSection.Paragraph(labels.sections().fanNone()));
		else{
			sections.add(new ReportSection.Paragraph(String.format(labels.sections().fanIntro(), ctx.formatInt(rows.size()))));
			sections.add(new ReportSection.Table(List.of(labels.sections().fanColumn("NAME"), labels.sections().fanColumn("KINSHIP"),
				labels.sections().fanColumn("ROLES"), labels.sections().fanColumn("EVENTS"), labels.sections().fanColumn("PERIOD"),
				labels.sections().fanColumn("PLACE"), labels.sections().fanColumn("STRENGTH")), rows));
			sections.add(new ReportSection.Paragraph("*" + labels.sections().fanNote() + "*"));
		}
		listener.onProgress(100, null);

		return new ReportDocument(title, ReportFormatters.escape(ctx.displayText(root)), sections, language, labels.sections().contents());
	}


	private List<String> row(final ReportContext ctx, final FLEFRecord person, final FanEntry entry){
		final String kinship = ctx.kinship()
			.shortTerm(entry.personId(), root.getId());
		return List.of(ReportFormatters.escape(ctx.displayText(person)),
			ReportFormatters.escape(ReportFormatters.isUsefulKinshipTerm(kinship)? kinship: StringUtils.EMPTY),
			roles(entry.ownRoles()) + SEPARATOR + roles(entry.otherRoles()),
			ctx.formatInt(entry.sharedEvents()), period(entry),
			ReportFormatters.escape(String.join("; ", entry.places())), ctx.formatInt(entry.score()));
	}

	/** @return the roles with how many times each one occurs, such as {@code witness ×2, midwife} */
	static String roles(final Map<String, Integer> roles){
		final List<String> parts = new ArrayList<>(roles.size());
		roles.entrySet()
			.stream()
			.sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
			.forEach(entry -> parts.add((StringUtils.isEmpty(entry.getKey())? "—": entry.getKey().toLowerCase(Locale.ROOT))
				+ (entry.getValue() > 1? " ×" + entry.getValue(): StringUtils.EMPTY)));
		return String.join(", ", parts);
	}

	private static String period(final FanEntry entry){
		if(entry.firstYear() == null)
			return StringUtils.EMPTY;

		return (entry.firstYear().equals(entry.lastYear())
			? String.valueOf(entry.firstYear())
			: entry.firstYear() + "-" + entry.lastYear());
	}

}
