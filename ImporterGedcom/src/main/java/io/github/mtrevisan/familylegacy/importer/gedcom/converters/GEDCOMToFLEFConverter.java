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
package io.github.mtrevisan.familylegacy.importer.gedcom.converters;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.importer.ImportReport;
import io.github.mtrevisan.familylegacy.importer.gedcom.GEDCOM7Normalizer;
import io.github.mtrevisan.familylegacy.importer.gedcom.GEDCOMHelper;
import io.github.mtrevisan.familylegacy.importer.gedcom.GEDCOMImportContext;
import io.github.mtrevisan.familylegacy.importer.gedcom.GEDCOMMapper;
import io.github.mtrevisan.familylegacy.importer.gedcom.GEDCOMNode;
import io.github.mtrevisan.familylegacy.importer.gedcom.IDGenerator;
import io.github.mtrevisan.familylegacy.importer.gedcom.UnconsumedTags;
import io.github.mtrevisan.familylegacy.importer.gedcom.XrefNormalizer;
import io.github.mtrevisan.familylegacy.io.ExtractMigration;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;


/**
 * Orchestrates the conversion of a GEDCOM forest into a FLEF model.
 * <p>
 * Notes are handled as inline NoteStructure (with mandatory audit)
 * and are not stored as separate top‑level records.
 * <p>
 * GEDCOM 5.5, 5.5.1, and 7 are supported: a GEDCOM 7 forest is first rewritten into the syntax of GEDCOM 5.5.1 (see
 * {@link GEDCOM7Normalizer}), and the structures that only GEDCOM 7 has are read by the converters.
 * <p>
 * The conversion happens in passes:
 * <ol>
 *   <li>Index the records and register their IDs.</li>
 *   <li>Convert submitters and the header.</li>
 *   <li>Convert the records that other records refer to: multimedia, repositories, sources (in this order, as a source refers
 *   to repositories and multimedia).</li>
 *   <li>Convert individuals and collect families.</li>
 *   <li>Resolve family links (spouse, parent‑child relationships, family events) and the sources of multimedia.</li>
 * </ol>
 */
public class GEDCOMToFLEFConverter {

	@FunctionalInterface
	public interface ProgressListener{
		/**
		 * @param percent 0-100, or a negative value for an indeterminate step
		 * @param message short description of the current step
		 */
		void onProgress(int percent, String message);
	}


	/** Records referred to by other records, converted first. */
	private static final List<String> REFERENCED_RECORD_TAGS = List.of(GEDCOMMapper.TAG_MULTIMEDIA, GEDCOMMapper.TAG_REPOSITORY, GEDCOMMapper.TAG_SOURCE);
	/** Records that refer to other records. */
	private static final Set<String> REFERRING_RECORD_TAGS = Set.of(GEDCOMMapper.TAG_INDIVIDUAL, GEDCOMMapper.TAG_FAMILY);


	/** The converters (also the one of Gramps) keep their state in statics (identifiers, deduplication, report): one conversion at a time. */
	public static final Object CONVERSION_LOCK = new Object();


	/** @return	The pages (PAGE, lower case) of the citations of each source, by the id of the source. */
	private static Map<String, Set<String>> collectCitedPages(final List<GEDCOMNode> nodes){
		final Map<String, Set<String>> pages = new HashMap<>(0);
		collectCitedPages(nodes, pages);
		return pages;
	}

	private static void collectCitedPages(final List<GEDCOMNode> nodes, final Map<String, Set<String>> pages){
		for(final GEDCOMNode node : nodes){
			if(GEDCOMMapper.TAG_SOURCE.equals(node.getTag())){
				final String sourceId = GEDCOMHelper.pointer(node.getValue());
				final String page = GEDCOMHelper.findFirstValue(node, GEDCOMMapper.TAG_PAGE);
				if(sourceId != null && page != null)
					pages.computeIfAbsent(sourceId, k -> new HashSet<>(1))
						.add(page.trim().toLowerCase(Locale.ROOT));
			}
			collectCitedPages(node.getChildren(), pages);
		}
	}


	private final FLEFModel model = new FLEFModel();

	// Shared context maps
	private final Map<String, FLEFRecord> individualMap = new HashMap<>();
	private final Map<String, FLEFRecord> familyMap = new HashMap<>();
	private final Map<String, FLEFRecord> sourceMap = new HashMap<>();
	private final Map<String, FLEFRecord> repositoryMap = new HashMap<>();
	private final Map<String, FLEFRecord> multimediaMap = new HashMap<>();
	private final Map<String, FLEFRecord> submitterMap = new HashMap<>();
	private final Map<String, GEDCOMNode> noteRawMap = new HashMap<>();
	private final Map<String, GEDCOMNode> recordsById = new HashMap<>();
	private final Map<String, GEDCOMNode> childFamilyLinks = new HashMap<>();

	private final PlaceCache placeCache = new PlaceCache(model);


	/** Convenience overload that runs the conversion without progress reporting. */
	public FLEFModel convert(final List<GEDCOMNode> roots){
		return convert(roots, (percent, message) -> {});
	}

	/**
	 * Converts the GEDCOM forest into a FLEFModel.
	 *
	 * @param roots the list of top‑level GEDCOM nodes
	 * @return a fully converted and validated FLEF model
	 */
	public FLEFModel convert(final List<GEDCOMNode> roots, final ProgressListener listener){
		return convert(roots, listener, new ImportReport());
	}

	/**
	 * Converts the GEDCOM forest into a FLEFModel, collecting what is discarded.
	 *
	 * @param roots the list of top‑level GEDCOM nodes
	 * @param report	filled with the important information that the conversion discards
	 * @return a fully converted and validated FLEF model
	 */
	public FLEFModel convert(final List<GEDCOMNode> roots, final ProgressListener listener, final ImportReport report){
		synchronized(CONVERSION_LOCK){
			GEDCOMImportContext.begin(report);
			try{
				return convertRecords(roots, listener);
			}
			finally{
				GEDCOMImportContext.end();
				//the whole imported model would stay reachable from the statics until the next import
				Deduplicator.reset();
				GEDCOMRecordBuilder.resetSourceEventTypes();
				IDGenerator.reset();
			}
		}
	}

	private FLEFModel convertRecords(final List<GEDCOMNode> roots, final ProgressListener listener){
		// ---- 0. GEDCOM 7 is read through the syntax of GEDCOM 5.5.1 ----
		if(GEDCOM7Normalizer.isGEDCOM7(roots))
			GEDCOM7Normalizer.normalize(roots);

		// ---- 1. Register all existing IDs (for IDGenerator) ----
		listener.onProgress(0, I18N.t("progress.gedcom.registering_ids"));
		Deduplicator.reset();
		GEDCOMRecordBuilder.resetSourceEventTypes();
		IDGenerator.reset();
		//the records get identifiers of the form of FLEF, and the pointers follow
		XrefNormalizer.normalize(roots);
		registerIds(roots);

		// the elements of a record without a date of its own are as old as the record, or as the file
		for(GEDCOMNode node : roots){
			if(GEDCOMMapper.TAG_HEADER.equals(node.getTag()))
				GEDCOMImportContext.registerFileDate(GEDCOMDateConverter.toDateTime(GEDCOMHelper.findFirstChild(node, GEDCOMMapper.TAG_DATE)));
			else
				GEDCOMImportContext.registerRecordDate(node.getXrefId(), AuditBuilder.dateTimeOf(node));
		}

		// index the records
		for(GEDCOMNode node : roots){
			final String xref = node.getXrefId();
			if(xref == null)
				continue;

			recordsById.putIfAbsent(xref, node);
			if(GEDCOMMapper.TAG_NOTE.equals(node.getTag()))
				noteRawMap.put(xref, node);
		}

		// the names of the levels of the places (HEAD.PLAC.FORM) are the default ones
		for(GEDCOMNode node : roots)
			if(GEDCOMMapper.TAG_HEADER.equals(node.getTag()))
				placeCache.setDefaultForm(GEDCOMHelper.findFirstValue(GEDCOMHelper.findFirstChild(node, GEDCOMMapper.TAG_PLACE), GEDCOMMapper.TAG_FORM));

		// ---- 2. Instantiate converters ----
		HeaderConverter headerConverter = new HeaderConverter(model, noteRawMap);
		SubmitterConverter submitterConverter = new SubmitterConverter(submitterMap, noteRawMap);
		MultimediaConverter multimediaConverter = new MultimediaConverter(model, multimediaMap, noteRawMap);
		RepositoryConverter repositoryConverter = new RepositoryConverter(model, repositoryMap, noteRawMap, placeCache);
		SourceConverter sourceConverter = new SourceConverter(model, noteRawMap, sourceMap, placeCache);
		sourceConverter.setCitedPages(collectCitedPages(roots));
		final AgeBirthConverter ageBirthConverter = new AgeBirthConverter(model);
		IndividualConverter individualConverter = new IndividualConverter(model, individualMap, noteRawMap, recordsById,
			childFamilyLinks, placeCache, ageBirthConverter);
		FamilyConverter familyConverter = new FamilyConverter(model, familyMap, individualMap, noteRawMap, recordsById,
			childFamilyLinks, placeCache, ageBirthConverter);

		listener.onProgress(10, I18N.t("progress.gedcom.parsing_records"));

		//the records that are converted one by one (the others are inlined or ignored)
		final int total = Math.max(1, (int)roots.stream()
			.filter(node -> REFERENCED_RECORD_TAGS.contains(node.getTag()) || REFERRING_RECORD_TAGS.contains(node.getTag()))
			.count());
		int done = 0;

		// ---- 3. Header and the records referred to by other records ----
		for(GEDCOMNode node : roots)
			if(GEDCOMMapper.TAG_SUBMITTER.equals(node.getTag()))
				submitterConverter.convert(node);
		for(GEDCOMNode node : roots)
			if(GEDCOMMapper.TAG_HEADER.equals(node.getTag()))
				headerConverter.convert(node, submitterMap);
		//a file without a header still gets one, with the data of the application
		if(roots.stream().noneMatch(node -> GEDCOMMapper.TAG_HEADER.equals(node.getTag())))
			headerConverter.convert(new GEDCOMNode(0, GEDCOMMapper.TAG_HEADER, null), submitterMap);
		for(final String tag : REFERENCED_RECORD_TAGS)
			for(GEDCOMNode node : roots){
				if(!tag.equals(node.getTag()))
					continue;

				switch(tag){
					case GEDCOMMapper.TAG_MULTIMEDIA -> multimediaConverter.convert(node);
					case GEDCOMMapper.TAG_REPOSITORY -> repositoryConverter.convert(node);
					default -> sourceConverter.convert(node);
				}

				done ++;
				listener.onProgress(10 + (int)(done * 60. / total), I18N.t("progress.gedcom.parsing_records"));
			}

		// the NOTE records are inlined where referred
		for(GEDCOMNode node : roots)
			if(GEDCOMMapper.TAG_NOTE.equals(node.getTag()) && node.getXrefId() != null){
				GEDCOMImportContext.setRecord(node.getXrefId());
				GEDCOMImportContext.reportIdentifiers(node, "");
				UnconsumedTags.report(node, GEDCOMMapper.NOTE_CONSUMED_TAGS, "");
			}

		// ---- 4. Records that refer to other records ----
		// NOTE records are inlined where referred; SUBN (submission records) are ignored.
		for(GEDCOMNode node : roots){
			if(!REFERRING_RECORD_TAGS.contains(node.getTag()))
				continue;

			if(node.getTag().equals(GEDCOMMapper.TAG_INDIVIDUAL))
				individualConverter.convert(node);
			else
				familyConverter.collect(node);

			done ++;
			listener.onProgress(10 + (int)(done * 60. / total), I18N.t("progress.gedcom.parsing_records"));
		}

		listener.onProgress(75, I18N.t("progress.gedcom.resolving_links"));

		// ---- 5. Second pass: resolve family links and the sources of the multimedia ----
		individualConverter.resolveEventAssociations();
		individualConverter.resolveFacts();
		familyConverter.resolveLinks();
		familyConverter.deriveStepRelationships();
		familyConverter.reportChildLinksWithoutChild();
		ageBirthConverter.convert();
		PosthumousAttributeDates.convert(model);
		multimediaConverter.linkSources();
		//the places with the same name and coordinates are the same place, whatever their jurisdictions
		PlaceMerger.merge(model);
		//the repositories with the same name are the same repository (before the sources, so that their citations agree)
		RepositoryMerger.merge(model, repositoryMap);
		//the sources with the same title and the same media are the same source
		SourceMerger.merge(model, sourceMap);

		// ---- 6. Add the records not yet in the model ----
		listener.onProgress(95, I18N.t("progress.gedcom.building_model"));
		addMissingRecords(individualMap);
		addMissingRecords(familyMap);
		addMissingRecords(sourceMap);
		addMissingRecords(repositoryMap);
		addMissingRecords(multimediaMap);
		// Submitters are not added as top‑level records; they are included in the header.
		//each extract becomes a record of the source cited (after the sources have been merged)
		ExtractMigration.migrate(model);

		listener.onProgress(100, I18N.t("progress.gedcom.done"));

		return model;
	}

	private void addMissingRecords(final Map<String, FLEFRecord> records){
		for(final FLEFRecord record : records.values())
			if(!model.hasRecord(record.getId()))
				model.addRecord(record);
	}

	/**
	 * Registers all existing IDs (from GEDCOM cross‑references) in the IDGenerator.
	 * This ensures that newly generated IDs start after the highest existing number.
	 */
	private void registerIds(List<GEDCOMNode> roots){
		for(GEDCOMNode node : roots){
			registerIdsRecursive(node);
		}
	}

	private void registerIdsRecursive(GEDCOMNode node){
		if(node.getXrefId() != null){
			IDGenerator.registerExistingId(node.getXrefId());
		}
		for(GEDCOMNode child : node.getChildren()){
			registerIdsRecursive(child);
		}
	}

}
