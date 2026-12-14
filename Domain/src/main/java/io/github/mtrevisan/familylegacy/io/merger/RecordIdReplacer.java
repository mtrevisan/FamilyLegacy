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
package io.github.mtrevisan.familylegacy.io.merger;

import io.github.mtrevisan.familylegacy.io.grammar.XrefPathIndex;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.NoteReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.text.CaseUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


/**
 * Replaces a record with another one in a model: the references to it, found through the Xref paths of the grammar, and the
 * {@code flef:} links in the notes.
 */
public final class RecordIdReplacer{

	private static final Logger LOGGER = LoggerFactory.getLogger(RecordIdReplacer.class);


	private static final String FLEF_LINK_PREFIX = FLEFModel.FLEF_LINK_PREFIX;
	/** The link to a record, as in {@code flef:I12}: the id is the longest run of the characters that can belong to an id. */
	private static final Pattern FLEF_LINK = Pattern.compile(Pattern.quote(FLEF_LINK_PREFIX) + "([A-Za-z][A-Za-z0-9_-]*)");
	private static final String TAG_NOTE_TEXT = NoteReader.TAG_TEXT;
	private static final String TAG_NOTE_TRANSLATION_TEXT = FLEFRecordHelper.composePath(NoteReader.TAG_TRANSLATION, NoteReader.TAG_TEXT);


	private RecordIdReplacer(){}


	/**
	 * Redirects, in the model, to {@code newId} every reference to {@code oldId}, strictly across pre-indexed Xref paths derived from the grammar,
	 * together with the {@code flef:} links in notes, then removes the record {@code oldId}.
	 *
	 * @param model the model to change
	 * @param oldId the ID to replace
	 * @param newId the target ID, of an existing record
	 * @throws IllegalArgumentException if {@code newId} is not a record of this model
	 */
	public static void replace(final FLEFModel model, final String oldId, final String newId){
		if(!XrefPathIndex.isInitialized())
			throw new IllegalStateException("Xref paths index is not initialized");

		if(StringUtils.isEmpty(oldId) || oldId.equals(newId))
			return;

		replaceAll(model, Map.of(oldId, newId));
	}

	/**
	 * Gives every id the last one of its chain: with {@code A -> B} and {@code B -> C}, a reference to A must end on C, because B is removed too
	 * (it would be left dangling). A cycle ({@code A -> B}, {@code B -> A}) ends on the id where it is closed: the one that is not replaced.
	 */
	static Map<String, String> resolveChains(final Map<String, String> replacements){
		final Map<String, String> resolved = new LinkedHashMap<>();
		for(final Map.Entry<String, String> entry : replacements.entrySet()){
			String target = entry.getValue();
			final Set<String> seen = new HashSet<>();
			seen.add(entry.getKey());
			while(target != null && replacements.containsKey(target) && seen.add(target))
				target = replacements.get(target);
			resolved.put(entry.getKey(), target);
		}
		return resolved;
	}

	/**
	 * Like {@link #replace(FLEFModel, String, String)} for many records at once: the records of the model are walked once (not once per
	 * replaced id), which is what merging thousands of duplicates needs.
	 *
	 * @param model the model to change
	 * @param replacements the ID to replace, with the target ID (of an existing record) of each
	 * @throws IllegalArgumentException if a target ID is not a record of this model (nothing is changed)
	 */
	public static void replaceAll(final FLEFModel model, final Map<String, String> replacements){
		if(!XrefPathIndex.isInitialized())
			throw new IllegalStateException("Xref paths index is not initialized");

		//the replacements by the Xref paths of the type of the target (the paths that can hold such a reference)
		final Map<String, Map<String, String>> byTargetType = new LinkedHashMap<>();
		final Map<String, String> all = new LinkedHashMap<>();
		for(final Map.Entry<String, String> entry : resolveChains(replacements).entrySet()){
			final String oldId = entry.getKey();
			final String newId = entry.getValue();
			if(StringUtils.isEmpty(oldId) || oldId.equals(newId))
				continue;

			final FLEFRecord newRecord = model.getRecordById(newId);
			if(newRecord == null)
				throw new IllegalArgumentException("Record does not exist: " + newId);

			final String newTargetRecordType = CaseUtils.toCamelCase(newRecord.getTag(), true, '_')
				+ XrefPathIndex.RECORD_UNION_NAME;
			byTargetType.computeIfAbsent(newTargetRecordType, k -> new HashMap<>())
				.put(oldId, newId);
			all.put(oldId, newId);
		}
		if(all.isEmpty())
			return;

		//the paths to search by the (lower case) type of the record that holds them
		final List<XrefTarget> targets = new ArrayList<>(byTargetType.size());
		for(final Map.Entry<String, Map<String, String>> entry : byTargetType.entrySet()){
			final Map<String, List<String>> pathsByRecordType = new HashMap<>();
			for(final String path : XrefPathIndex.getPaths(entry.getKey())){
				final int searchRecordTypeIndex = path.indexOf('.');
				pathsByRecordType.computeIfAbsent(path.substring(0, searchRecordTypeIndex).toLowerCase(Locale.ROOT), k -> new ArrayList<>())
					.add(path.substring(searchRecordTypeIndex + 1));
			}
			if(!pathsByRecordType.isEmpty())
				targets.add(new XrefTarget(pathsByRecordType, entry.getValue()));
		}

		// Iterate once through all records in the model to update structural Xref fields
		for(final FLEFRecord record : model.getRecords()){
			final String recordType = (record.getTag() != null? record.getTag().toLowerCase(Locale.ROOT): null);
			for(final XrefTarget target : targets){
				final List<String> searchPaths = target.pathsByRecordType().get(recordType);
				if(searchPaths == null)
					continue;

				for(final String searchPath : searchPaths)
					for(final FLEFRecord node : FLEFRecordHelper.findChildren(record, searchPath)){
						final String newId = target.replacements().get(node.getValue());
						if(newId != null){
							LOGGER.debug("Updated Xref ID from {} to {} in record {}, path {}", node.getValue(), newId, record.getId(),
								searchPath);

							node.setValue(newId);
						}
					}
			}
		}

		// Iterate through all records to update flef: links inside NoteStructure text fields and translations; the id of a link ends at the
		// first character that cannot belong to an id, so that flef:I1 does not match flef:I12
		for(final FLEFRecord record : model.getRecords())
			updateNoteLinksRecursive(record, all);

		// The old records are now unreferenced: remove them from the records and from every index
		for(final Map.Entry<String, String> entry : all.entrySet())
			model.tags().merge(entry.getKey(), entry.getValue());
		model.removeAllRecords(all.keySet());

		LOGGER.info("Replaced {} records", all.size());
	}

	/**
	 * Recursively searches for note nodes and updates markdown flef: URI references in their text and translations.
	 *
	 * @param record       the current FLEF record being inspected
	 * @param replacements the ID to replace, with the new ID of each
	 */
	private static void updateNoteLinksRecursive(final FLEFRecord record, final Map<String, String> replacements){
		if(record == null)
			return;

		// If the record is a note structure, check and replace within its text field and the text of its translations
		if(NoteReader.isOfType(record)){
			final List<FLEFRecord> textNodes = new ArrayList<>(FLEFRecordHelper.findChildren(record, TAG_NOTE_TEXT));
			textNodes.addAll(FLEFRecordHelper.findChildren(record, TAG_NOTE_TRANSLATION_TEXT));
			for(final FLEFRecord textNode : textNodes){
				final String text = textNode.getValue();
				if(text == null || !text.contains(FLEF_LINK_PREFIX))
					continue;

				final String updatedText = replaceLinks(text, replacements);
				if(!updatedText.equals(text)){
					textNode.setValue(updatedText);

					LOGGER.debug("Updated markdown note link in record {}", record.getId());
				}
			}
		}

		// Recursively inspect child nodes (including translations or nested structures)
		final List<FLEFRecord> children = record.getChildren();
		for(int i = 0, childrenSize = children.size(); i < childrenSize; i ++){
			final FLEFRecord child = children.get(i);

			updateNoteLinksRecursive(child, replacements);
		}
	}

	private static String replaceLinks(final String text, final Map<String, String> replacements){
		final Matcher matcher = FLEF_LINK.matcher(text);
		final StringBuilder sb = new StringBuilder(text.length());
		while(matcher.find()){
			final String newId = replacements.get(matcher.group(1));
			matcher.appendReplacement(sb, Matcher.quoteReplacement(newId != null? FLEF_LINK_PREFIX + newId: matcher.group()));
		}
		matcher.appendTail(sb);
		return sb.toString();
	}


	/** The Xref paths (by the lower case type of the record that holds them, relative to it) that can refer to some records, and the replacements. */
	private record XrefTarget(Map<String, List<String>> pathsByRecordType, Map<String, String> replacements){}

}
