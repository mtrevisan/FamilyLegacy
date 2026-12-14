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

import io.github.mtrevisan.familylegacy.io.model.readers.MediaReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.preferences.MediaPathDisplay;
import io.github.mtrevisan.familylegacy.reports.index.ReportFormatters;
import io.github.mtrevisan.reports.ReportSection;
import org.apache.commons.lang3.StringUtils;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;


/**
 * Builds the main section for a document report (root = {@code document} record).
 *
 * <p>Renders:</p>
 * <ul>
 *   <li>the document's URI, description and mapping;</li>
 *   <li>an embedded preview when the URI points to a local image;</li>
 *   <li>every source that references this document directly;</li>
 *   <li>every citation that references this document through an
 *       {@code extract.media_part.media} node;</li>
 *   <li>notes, audit and privacy of the document itself.</li>
 * </ul>
 */
public final class MediaRootSection implements SectionBuilder{

	private final ReportContext ctx;


	public MediaRootSection(final ReportContext ctx){
		this.ctx = ctx;
	}


	@Override
	public List<ReportSection> build(){
		if(!ctx.isDocumentRoot())
			return List.of();

		final List<ReportSection> out = new ArrayList<>();
		final String title = documentTitle(ctx.root);
		out.add(new ReportSection.Heading(1, String.format(
			ctx.labels.sections().documentOf(), ReportFormatters.escape(title))));

		writePreview(out);
		writeBasicInfo(out);
		writeReferencingSources(out);
		writeReferencingCitations(out);

		if(ctx.writesNotes())
			out.addAll(ctx.citations().rootNotes(ctx.root));
		out.addAll(ctx.citations().audit(ctx.root));
		out.addAll(ctx.citations().privacyInfo(ctx.root));
		return out;
	}


	private void writePreview(final List<ReportSection> out){
		final String uri = FLEFRecordHelper.getChildValue(ctx.root, MediaReader.TAG_URI);
		if(StringUtils.isEmpty(uri))
			return;
		try{
			out.add(new ReportSection.Image(Path.of(uri), documentTitle(ctx.root)));
		}
		catch(final RuntimeException e){
			//not a local file
			ReportImages.skipped(uri, e);
		}
	}


	private void writeBasicInfo(final List<ReportSection> out){
		final List<String> rows = new ArrayList<>();
		ReportFormatters.appendIfPresent(rows, ctx.labels.sections().documentUri(),
			MediaPathDisplay.display(FLEFRecordHelper.getChildValue(ctx.root, MediaReader.TAG_URI)));
		ReportFormatters.appendIfPresent(rows, ctx.labels.sections().documentDescription(),
			FLEFRecordHelper.getChildValue(ctx.root, MediaReader.TAG_DESCRIPTION));
		ReportFormatters.appendIfPresent(rows, ctx.labels.sections().documentMapping(),
			ctx.labels.enumValue("enum.media.mapping", 
				FLEFRecordHelper.getChildValue(ctx.root, MediaReader.TAG_MAPPING)));
		if(!rows.isEmpty())
			out.add(new ReportSection.BulletList(rows));
	}


	private void writeReferencingSources(final List<ReportSection> out){
		final List<FLEFRecord> sources = ctx.index.sourcesOfDocument(ctx.root);
		if(sources.isEmpty())
			return;

		out.add(new ReportSection.Heading(2, ctx.labels.sections().documentReferencedBySources()));
		final List<String> items = new ArrayList<>(sources.size());
		for(final FLEFRecord src : sources)
			items.add(ReportFormatters.escape(ctx.sourceTitle(src.getId())));
		out.add(new ReportSection.BulletList(items));
	}


	private void writeReferencingCitations(final List<ReportSection> out){
		final List<FLEFRecord> citations = ctx.index.citationsOfDocument(ctx.root);
		if(citations.isEmpty())
			return;

		out.add(new ReportSection.Heading(2, ctx.labels.sections().documentReferencedByCitations()));
		final List<String> items = new ArrayList<>(citations.size());
		for(final FLEFRecord cit : citations){
			if(!ctx.isVisible(cit))
				continue;
			final String locator = FLEFRecordHelper.getChildValue(cit, SourceCitationReader.TAG_LOCATOR);
			final StringBuilder sb = new StringBuilder();
			sb.append(ReportFormatters.escape(ReportFormatters.orEmpty(cit.getId())));
			if(locator != null)
				sb.append(" — *").append(ReportFormatters.escape(locator)).append('*');
			items.add(sb.toString());
		}
		if(!items.isEmpty())
			out.add(new ReportSection.BulletList(items));
	}


	private static String documentTitle(final FLEFRecord doc){
		final String desc = FLEFRecordHelper.getChildValue(doc, MediaReader.TAG_DESCRIPTION);
		if(desc != null && !desc.isBlank())
			return desc.trim();
		final String uri = FLEFRecordHelper.getChildValue(doc, MediaReader.TAG_URI);
		if(uri != null && !uri.isBlank()){
			final int slash = uri.lastIndexOf('/');
			return (slash >= 0? uri.substring(slash + 1): uri);
		}
		return ReportFormatters.orEmpty(doc.getId());
	}

}
