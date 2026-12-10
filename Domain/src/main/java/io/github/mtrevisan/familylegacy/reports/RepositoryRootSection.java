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

import io.github.mtrevisan.familylegacy.io.model.readers.IdentifierReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RepositoryCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RepositoryReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateService;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.reports.index.ReportFormatters;
import io.github.mtrevisan.reports.ReportSection;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;


/**
 * Builds the main section for a repository report (root = {@code repository} record).
 *
 * <p>Renders:</p>
 * <ul>
 *   <li>the type of the repository;</li>
 *   <li>primary and secondary names, with type and locale;</li>
 *   <li>custodian;</li>
 *   <li>place;</li>
 *   <li>contacts;</li>
 *   <li>every source stored in this repository, with locator and media type;</li>
 *   <li>notes, sources, audit and privacy of the repository itself.</li>
 * </ul>
 */
public final class RepositoryRootSection implements SectionBuilder{



	private final ReportContext ctx;


	public RepositoryRootSection(final ReportContext ctx){
		this.ctx = ctx;
	}


	@Override
	public List<ReportSection> build(){
		if(!ctx.isRepositoryRoot())
			return List.of();

		final List<ReportSection> out = new ArrayList<>();
		out.add(new ReportSection.Heading(1, String.format(
			ctx.labels.sections().repositoryOf(),
			ReportFormatters.escape(RepositoryBlocks.primaryName(ctx.root)))));

		writeBasicInfo(out);
		RepositoryBlocks.names(ctx, out, ctx.root);
		RepositoryBlocks.custodian(ctx, out, ctx.root);
		RepositoryBlocks.place(ctx, out, ctx.root);
		RepositoryBlocks.contacts(ctx, out, ctx.root);
		writeSources(out);

		if(ctx.writesNotes())
			out.addAll(ctx.citations().rootNotes(ctx.root));
		if(ctx.config.sources())
			out.addAll(ctx.citations().citations(ctx.root));
		out.addAll(ctx.citations().audit(ctx.root));
		out.addAll(ctx.citations().privacyInfo(ctx.root));
		return out;
	}


	private void writeBasicInfo(final List<ReportSection> out){
		final List<String> rows = new ArrayList<>();
		ReportFormatters.appendIfPresent(rows, ctx.labels.sections().type(),
			ctx.labels.enumValue("enum.repository.type", RepositoryReader.extractType(ctx.root)));
		if(!rows.isEmpty())
			out.add(new ReportSection.BulletList(rows));
	}






	private void writeSources(final List<ReportSection> out){
		final List<FLEFRecord> sources = ctx.index.sourcesOfRepository(ctx.root);
		if(sources.isEmpty())
			return;

		out.add(new ReportSection.Heading(2, ctx.labels.sections().repositorySources()));
		for(final FLEFRecord src : sources){
			final String title = ctx.sourceTitle(src.getId());
			out.add(new ReportSection.Heading(3, ReportFormatters.escape(title)));

			final List<String> rows = new ArrayList<>();
			ReportFormatters.appendIfPresent(rows, ctx.labels.sections().sourceAuthor(),
				FLEFRecordHelper.getChildValue(src, SourceReader.TAG_AUTHOR));
			ReportFormatters.appendIfPresent(rows, ctx.labels.sections().sourceDate(),
				DateService.getDateDisplayText(src));
			ReportFormatters.appendIfPresent(rows, ctx.labels.sections().sourceKind(),
				ctx.labels.enumValue("enum.source.kind", FLEFRecordHelper.getChildValue(src, SourceReader.TAG_KIND)));
			ReportFormatters.appendIfPresent(rows, ctx.labels.sections().sourceMediaType(),
				FLEFRecordHelper.getChildValue(src, SourceReader.TAG_MEDIA_TYPE));

			// Where this source is found within the repository: identifiers and locator(s).
			for(final FLEFRecord rc : ctx.index.repositoriesOfSource(src)){
				final String rid = RepositoryCitationReader.extractRepository(rc);
				if(!ctx.root.getId().equals(rid))
					continue;
				//where the source is found in this repository: shelf mark, call number, classification number
				for(final FLEFRecord identifier : RepositoryCitationReader.extractIdentifiers(rc)){
					final String value = FLEFRecordHelper.getChildValue(identifier, IdentifierReader.TAG_VALUE);
					if(value != null && !value.isBlank())
						rows.add("**" + ReportFormatters.escape(ctx.labels.enumValue(ReportFormatters.IDENTIFIER_SCHEME_PREFIX,
							StringUtils.defaultIfBlank(IdentifierReader.extractScheme(identifier), IdentifierReader.ENUM_SCHEME_CALL_NUMBER)))
							+ ":** " + ReportFormatters.escape(value));
				}
				final String locator = FLEFRecordHelper.getChildValue(rc, RepositoryCitationReader.TAG_LOCATOR);
				if(locator != null && !locator.isBlank())
					rows.add("**" + ctx.labels.sections().sourceLocator() + ":** "
						+ ReportFormatters.escape(locator));
			}

			if(!rows.isEmpty())
				out.add(new ReportSection.BulletList(rows));
		}
	}

}
