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

import io.github.mtrevisan.familylegacy.io.model.readers.RepositoryCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RepositoryReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.reports.index.ReportFormatters;
import io.github.mtrevisan.reports.ReportSection;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;


/**
 * Builds the Repositories section.
 *
 * <p>For every source cited by the root (directly, or through its events,
 * attributes, relationships or participations), the section collects the
 * referenced {@code repository} records and renders each with:</p>
 * <ul>
 *   <li>its names, with type and locale;</li>
 *   <li>the custodian (an individual reference);</li>
 *   <li>its place;</li>
 *   <li>its contacts (email, phone, website, ...);</li>
 *   <li>its notes, sources, privacy and audit.</li>
 * </ul>
 *
 * <p>The section is emitted only when {@code config.repositories()} is
 * enabled and at least one repository is reachable.</p>
 */
public final class RepositorySection implements SectionBuilder{

	private final ReportContext ctx;


	public RepositorySection(final ReportContext ctx){
		this.ctx = ctx;
	}


	@Override
	public List<ReportSection> build(){
		if(!ctx.config.repositories())
			return List.of();

		final List<FLEFRecord> repos = collectRepositories();
		if(repos.isEmpty())
			return List.of();

		final List<ReportSection> out = new ArrayList<>();
		out.add(new ReportSection.Heading(1, ctx.labels.sections().repositories()));
		for(final FLEFRecord repo : repos)
			appendRepository(out, repo);
		return out;
	}


	/* ======================================================================
	 *                          Collection
	 * ====================================================================== */

	private List<FLEFRecord> collectRepositories(){
		final Set<String> ids = new LinkedHashSet<>();

		// Every source cited anywhere in the report.
		for(final String sid : SourceCollector.collect(ctx))
			collectFromSource(sid, ids);

		//(the sources cited by the relationships of the subjects, and by the memberships of a group, are already collected: those of
		//the other relationships of the file have nothing to do with the report)

		final List<FLEFRecord> out = new ArrayList<>(ids.size());
		for(final String id : ids){
			final FLEFRecord repo = ctx.visible(ctx.model.getRecordById(id));
			if(repo != null)
				out.add(repo);
		}
		return out;
	}

	private void collectFromSource(final String sourceId, final Set<String> out){
		if(sourceId == null)
			return;
		final FLEFRecord src = ctx.model.getRecordById(sourceId);
		if(src == null)
			return;
		for(final FLEFRecord rc : FLEFRecordHelper.findChildren(src, RepositoryReader.TYPE)){
			final String rid = RepositoryCitationReader.extractRepository(rc);
			if(rid != null)
				out.add(rid);
		}
	}


	/* ======================================================================
	 *                          Rendering
	 * ====================================================================== */

	private void appendRepository(final List<ReportSection> out, final FLEFRecord repo){
		out.add(new ReportSection.Heading(2, ReportFormatters.escape(
			RepositoryBlocks.primaryName(repo))));

		RepositoryBlocks.names(ctx, out, repo);
		RepositoryBlocks.custodian(ctx, out, repo);
		RepositoryBlocks.place(ctx, out, repo);
		RepositoryBlocks.contacts(ctx, out, repo);

		if(ctx.writesNotes())
			out.addAll(ctx.citations().notes(repo));
		if(ctx.config.sources())
			out.addAll(ctx.citations().citations(repo));
		out.addAll(ctx.citations().audit(repo));
	}

}
