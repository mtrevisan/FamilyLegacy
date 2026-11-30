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
package io.github.mtrevisan.familylegacy.proposals;

import io.github.mtrevisan.familylegacy.preferences.ProjectMeta;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;


/**
 * Keeps the proposals of a file next to it, in {@code <file>.flef.meta/proposals.properties} (they are not genealogy: they are not in the
 * FLEF file, and travel with it as the tags and the saved searches do). A proposal that cannot be read is skipped, never a reason not to
 * open the file.
 */
public final class ProposalStore{

	private static final Logger LOGGER = LoggerFactory.getLogger(ProposalStore.class);

	private static final String FILE_NAME = "proposals.properties";
	private static final String RECORD_SEPARATOR = ",";


	private ProposalStore(){}


	/** @return	The file that keeps the proposals of the document (that may not exist). */
	public static Path file(final String documentPath){
		return ProjectMeta.file(documentPath, FILE_NAME);
	}

	/** @return	The proposals kept for the document, oldest first. */
	public static List<Proposal> load(final String documentPath){
		final List<Proposal> list = new ArrayList<>();
		if(documentPath == null)
			return list;

		final Properties props = ProjectMeta.read(file(documentPath));
		for(int i = 0; props.containsKey(key(i, "id")); i ++)
			try{
				list.add(new Proposal(props.getProperty(key(i, "id")), ProposalKind.valueOf(props.getProperty(key(i, "kind"))),
					props.getProperty(key(i, "title")), props.getProperty(key(i, "text")), props.getProperty(key(i, "rationale")),
					recordsOf(props.getProperty(key(i, "records"), StringUtils.EMPTY)), props.getProperty(key(i, "origin"), StringUtils.EMPTY),
					Instant.parse(props.getProperty(key(i, "created"))), Instant.parse(props.getProperty(key(i, "expires"))),
					blankToNull(props.getProperty(key(i, "priority"))), blankToNull(props.getProperty(key(i, "due"))),
					blankToNull(props.getProperty(key(i, "note_kind")))));
			}
			catch(final RuntimeException e){
				LOGGER.warn("Skipped a proposal that cannot be read: {}", e.toString());
			}
		return list;
	}

	/** Writes the proposals, replacing the ones that were there; nothing is written if there are none and no file exists. */
	public static boolean save(final String documentPath, final List<Proposal> proposals){
		if(documentPath == null)
			return false;

		final Path file = file(documentPath);
		if(proposals.isEmpty() && !Files.exists(file))
			return false;

		final Properties props = new Properties();
		int i = 0;
		for(final Proposal proposal : proposals){
			props.setProperty(key(i, "id"), proposal.id());
			props.setProperty(key(i, "kind"), proposal.kind().name());
			props.setProperty(key(i, "title"), proposal.title());
			props.setProperty(key(i, "text"), proposal.text());
			props.setProperty(key(i, "rationale"), proposal.rationale());
			props.setProperty(key(i, "records"), String.join(RECORD_SEPARATOR, proposal.recordIds()));
			props.setProperty(key(i, "origin"), proposal.origin());
			props.setProperty(key(i, "created"), proposal.created().toString());
			props.setProperty(key(i, "expires"), proposal.expires().toString());
			if(proposal.priority() != null)
				props.setProperty(key(i, "priority"), proposal.priority());
			if(proposal.dueDate() != null)
				props.setProperty(key(i, "due"), proposal.dueDate());
			if(proposal.noteKind() != null)
				props.setProperty(key(i, "note_kind"), proposal.noteKind());
			i ++;
		}
		return ProjectMeta.write(file, props, "proposals");
	}

	private static String key(final int index, final String field){
		return "proposal." + index + "." + field;
	}

	private static List<String> recordsOf(final String text){
		final List<String> ids = new ArrayList<>();
		for(final String id : StringUtils.split(text, RECORD_SEPARATOR))
			if(!id.isBlank())
				ids.add(id.strip());
		return ids;
	}

	private static String blankToNull(final String text){
		return (StringUtils.isBlank(text)? null: text);
	}

}
