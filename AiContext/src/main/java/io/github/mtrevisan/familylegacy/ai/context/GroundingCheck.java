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
package io.github.mtrevisan.familylegacy.ai.context;

import io.github.mtrevisan.familylegacy.ai.privacy.AiPrivacyGate;
import io.github.mtrevisan.familylegacy.ai.privacy.Exposure;
import io.github.mtrevisan.familylegacy.externalcontext.HistoricalKnowledge;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.RecordAddress;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;


/**
 * Checks that an answer of an AI is grounded in the file: every address it cites ({@code flef:E5}) must be a record that is there and that
 * the AI may know. An address that fails is invented, or comes from somewhere it should not (a record the privacy rules left out); the two
 * are not told apart, as a record that may not be given is not told apart from one that does not exist.
 * <p>
 * It checks the <em>addresses</em>, not the truth of what is said about them: it cannot tell whether a statement follows from the record it
 * cites. It also counts the paragraphs that cite nothing, as a sign of statements that are not grounded (a heading, or a short line, is
 * not one).
 * </p>
 */
public final class GroundingCheck{

	/** A paragraph shorter than this is not a statement: a heading, a label, a short item. */
	private static final int MIN_STATEMENT_LENGTH = 60;
	private static final int MAX_EXAMPLES = 5;


	/**
	 * What the check found.
	 *
	 * @param addresses	The records the answer cites, each once, in the order they are written.
	 * @param unresolved	The ones that are not records of the file, or that may not be given.
	 * @param uncitedParagraphs	How many paragraphs say something and cite nothing.
	 * @param uncitedExamples	The start of the first of them.
	 */
	public record Result(List<String> addresses, List<String> unresolved, int uncitedParagraphs, List<String> uncitedExamples){

		/** @return	Whether every address that was cited is a record the answer may rely on (a paragraph with no address does not fail it). */
		public boolean passed(){
			return unresolved.isEmpty();
		}

	}


	private GroundingCheck(){}


	/**
	 * @param model	The file.
	 * @param gate	What may be named.
	 * @param answer	The answer of the AI.
	 * @return	What was found.
	 */
	public static Result check(final FLEFModel model, final AiPrivacyGate gate, final String answer){
		return check(model, gate, answer, null);
	}

	/**
	 * @param model	The file.
	 * @param gate	What may be named.
	 * @param answer	The answer of the AI.
	 * @param history	The historical dataset, {@code null} if none is installed (an address of an entry of the dataset is then not a record
	 * 	it may rely on).
	 * @return	What was found.
	 */
	public static Result check(final FLEFModel model, final AiPrivacyGate gate, final String answer, final HistoricalKnowledge history){
		final List<String> addresses = new ArrayList<>();
		final List<String> unresolved = new ArrayList<>();
		for(final RecordAddress address : RecordAddress.findAll(answer)){
			addresses.add(address.uri());
			if(!address.exists(model) || gate.exposure(address.id()) == Exposure.HIDDEN)
				unresolved.add(address.uri());
		}
		//the entries of the historical dataset: an answer about history without one that exists is not grounded
		for(final String id : historyIds(answer)){
			addresses.add(HistoricalKnowledge.PREFIX + id);
			if(history == null || !history.knows(id))
				unresolved.add(HistoricalKnowledge.PREFIX + id);
		}

		int uncited = 0;
		final List<String> examples = new ArrayList<>();
		if(StringUtils.isNotBlank(answer))
			for(final String paragraph : StringUtils.splitByWholeSeparator(answer.replace("\r", ""), "\n\n")){
				final String text = paragraph.strip();
				if(text.length() < MIN_STATEMENT_LENGTH || text.startsWith("#") || !RecordAddress.findAll(text).isEmpty() || !historyIds(text).isEmpty())
					continue;

				uncited ++;
				if(examples.size() < MAX_EXAMPLES)
					examples.add(StringUtils.abbreviate(StringUtils.normalizeSpace(text), 80));
			}
		return new Result(addresses, unresolved, uncited, examples);
	}

	/** @return	The identifiers of the entries of the historical dataset that the text cites ({@code hist:J7} gives {@code J7}), each once. */
	private static List<String> historyIds(final String text){
		final List<String> ids = new ArrayList<>();
		if(text == null)
			return ids;

		int from = 0;
		while(true){
			final int index = text.indexOf(HistoricalKnowledge.PREFIX, from);
			if(index < 0)
				return ids;

			int end = index + HistoricalKnowledge.PREFIX.length();
			while(end < text.length() && (Character.isLetterOrDigit(text.charAt(end)) || text.charAt(end) == '_' || text.charAt(end) == '-' || text.charAt(end) == '.'))
				end ++;
			String id = text.substring(index + HistoricalKnowledge.PREFIX.length(), end);
			while(id.endsWith(".") || id.endsWith("-"))
				id = id.substring(0, id.length() - 1);
			if(!id.isEmpty() && !ids.contains(id))
				ids.add(id);
			from = Math.max(end, index + 1);
		}
	}

}
