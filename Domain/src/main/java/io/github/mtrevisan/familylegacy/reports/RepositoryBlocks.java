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

import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NameReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RepositoryReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.reports.index.ReportFormatters;
import io.github.mtrevisan.reports.ReportSection;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;


/** The blocks that describe a repository, shared by the repository report and by the repositories section of the other reports. */
final class RepositoryBlocks{

	private RepositoryBlocks(){}


	/** The other names of the repository, with type and locale (nothing if it has only one). */
	static void names(final ReportContext ctx, final List<ReportSection> out, final FLEFRecord repo){
		final List<FLEFRecord> names = FLEFRecordHelper.findChildren(repo, RepositoryReader.TAG_NAME);
		if(names.size() <= 1)
			return;

		final FLEFRecord primary = RecordNames.primaryNode(repo, RepositoryReader.TAG_NAME);
		final List<String> rows = new ArrayList<>();
		for(final FLEFRecord n : names){
			if(n == primary)
				continue;

			final String type = FLEFRecordHelper.getChildValue(n, NameReader.TAG_TYPE);
			final String value = FLEFRecordHelper.getChildValue(n, NameReader.TAG_VALUE);
			final String locale = FLEFRecordHelper.getChildValue(n, NameReader.TAG_LOCALE);
			if(StringUtils.isEmpty(value))
				continue;

			rows.add(RecordNames.line(ctx, type, value, locale));
		}
		if(!rows.isEmpty())
			out.add(new ReportSection.BulletList(rows));
	}

	static void custodian(final ReportContext ctx, final List<ReportSection> out, final FLEFRecord repo){
		final String custId = repo.extractReferencedId(RepositoryReader.TAG_CUSTODIAN, IndividualReader.TYPE);
		if(custId == null)
			return;
		final FLEFRecord cust = ctx.visible(ctx.model.getRecordById(custId));
		if(cust == null)
			return;
		out.add(new ReportSection.Paragraph(
			"**" + ctx.labels.sections().repositoryCustodian() + ":** "
				+ ReportFormatters.escape(ctx.displayText(cust))));
	}

	static void place(final ReportContext ctx, final List<ReportSection> out, final FLEFRecord repo){
		final String place = PlaceCitationReader.extractPlace(repo, ctx.model);
		if(place == null)
			return;
		out.add(new ReportSection.Paragraph(
			"**" + ctx.labels.sections().place() + ":** " + ReportFormatters.escape(place)));
	}

	static void contacts(final ReportContext ctx, final List<ReportSection> out, final FLEFRecord repo){
		final List<String> rows = new ArrayList<>();
		for(final FLEFRecord contact : ctx.visibleChildren(repo, RepositoryReader.TAG_CONTACT)){
			final String rendered = ReportFormatters.renderContact(contact, ctx.labels);
			if(rendered != null)
				rows.add(rendered);
		}
		if(!rows.isEmpty())
			out.add(new ReportSection.BulletList(rows));
	}


	/** @return	The official name if there is one, otherwise the first name. */
	static String primaryName(final FLEFRecord repo){
		return RecordNames.primary(repo, RepositoryReader.TAG_NAME);
	}

}
