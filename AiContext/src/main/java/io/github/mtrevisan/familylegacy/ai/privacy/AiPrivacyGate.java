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
package io.github.mtrevisan.familylegacy.ai.privacy;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PrivacyReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.privacy.PrivacyLevel;
import io.github.mtrevisan.familylegacy.privacy.PrivacyResolver;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;


/**
 * Decides what of a file may leave the process, for every output towards an AI (a context package, the answer of a tool, a prompt): all
 * the later phases go through it, none reads the model on its own.
 * <p>
 * It is independent of the privacy policy chosen for the views and the reports (that is a choice about what to show on the screen, this
 * is about what to hand to somebody else), and it only reads the privacy of the records as the protocol defines it
 * ({@link PrivacyResolver}). The rules, by {@link AiScope}:
 * </p>
 * <ul>
 * 	<li>a {@code confidential} record (declared, or a national identification number) is {@link Exposure#HIDDEN} for everybody;</li>
 * 	<li>{@link AiScope#LOCAL_ONLY}: everything else is {@link Exposure#VISIBLE}, the living people too;</li>
 * 	<li>{@link AiScope#EXTERNAL}: an individual that may be living is {@link Exposure#MASKED} (its name is replaced by
 * 	{@value #LIVING_LABEL}); a record about such an individual (its attributes, its birth, its relationships, its media) is
 * 	{@link Exposure#HIDDEN}; any other restriction (declared {@code restricted}, or inherited from one) is {@link Exposure#HIDDEN};
 * 	an event in which a living person only took part as witness, midwife or the like stays visible, and the person is masked in it;</li>
 * 	<li>the free text (notes, transcriptions, descriptions) may name anybody: for {@link AiScope#EXTERNAL} it is given only if the user
 * 	allowed it, and only of the records that are themselves {@link Exposure#VISIBLE}.</li>
 * </ul>
 * Whoever builds an output has to ask the gate about <em>every</em> record it names, not only about the one it is describing: the
 * participants of an event, the relatives of an individual, the places and the sources of a citation.
 * <p>
 * The gate is a snapshot of the privacy of the file, like the resolver: create a new one when the file changes.
 * </p>
 */
public final class AiPrivacyGate{

	/** What is written instead of the name of an individual that may be living. */
	public static final String LIVING_LABEL = "Living";


	private final FLEFModel model;
	private final AiScope scope;
	private final boolean allowFreeText;
	private final PrivacyResolver resolver;


	/**
	 * @param model	The file.
	 * @param scope	Where the data go to.
	 * @param allowFreeText	Whether the free text of the records may go to an {@link AiScope#EXTERNAL} destination (the user decides); it is
	 * 	always allowed for {@link AiScope#LOCAL_ONLY}.
	 */
	public AiPrivacyGate(final FLEFModel model, final AiScope scope, final boolean allowFreeText){
		this(model, scope, allowFreeText, LocalDate.now());
	}

	/** @param evaluationDate	The date the privacy of the records is evaluated on (it decides who may be living, and what expired). */
	public AiPrivacyGate(final FLEFModel model, final AiScope scope, final boolean allowFreeText, final LocalDate evaluationDate){
		if(model == null || scope == null)
			throw new IllegalArgumentException("A gate needs a model and a scope");

		this.model = model;
		this.scope = scope;
		this.allowFreeText = allowFreeText;
		resolver = new PrivacyResolver(model, evaluationDate);
	}


	public AiScope scope(){
		return scope;
	}


	/** @return	What may be known of the record; a {@code null} record is {@link Exposure#HIDDEN}. */
	public Exposure exposure(final FLEFRecord record){
		if(record == null)
			return Exposure.HIDDEN;

		final PrivacyResolver.Effective effective = resolver.describe(record);
		if(effective.level() == PrivacyLevel.CONFIDENTIAL)
			return Exposure.HIDDEN;
		if(scope == AiScope.LOCAL_ONLY || !effective.isRestricted())
			return Exposure.VISIBLE;

		//outside: only what is restricted because somebody may be living is treated as such, any other restriction is a no
		if(!PrivacyReader.ENUM_REASON_LIVING_PERSON.equals(effective.reason())
				|| effective.origin() == PrivacyResolver.Origin.DECLARED)
			return Exposure.HIDDEN;
		if(IndividualReader.isOfType(record))
			return Exposure.MASKED;
		return (resolver.concernsLiving(record)? Exposure.HIDDEN: Exposure.VISIBLE);
	}

	/** @return	What may be known of the record with the identifier ({@link Exposure#HIDDEN} if there is none). */
	public Exposure exposure(final String recordId){
		return exposure(recordId != null? model.getRecordById(recordId): null);
	}

	/** @return	Whether the record may be named at all (it is {@link Exposure#VISIBLE} or {@link Exposure#MASKED}). */
	public boolean mayName(final String recordId){
		return (exposure(recordId) != Exposure.HIDDEN);
	}

	/** @return	The identifiers that may be named, in the same order. */
	public List<String> mayNameAmong(final Collection<String> recordIds){
		final List<String> allowed = new ArrayList<>(recordIds.size());
		for(final String id : recordIds)
			if(mayName(id))
				allowed.add(id);
		return allowed;
	}

	/**
	 * @param individual	An individual.
	 * @return	How to call it: its name if it is {@link Exposure#VISIBLE} (its identifier if it has no name), {@value #LIVING_LABEL} if it
	 * 	is {@link Exposure#MASKED}, {@code null} if it is {@link Exposure#HIDDEN}.
	 */
	public String label(final FLEFRecord individual){
		return switch(exposure(individual)){
			case VISIBLE -> {
				final String name = IndividualReader.extractPrimaryFullname(individual);
				yield (name != null && !name.isBlank()? name: individual.getId());
			}
			case MASKED -> LIVING_LABEL;
			case HIDDEN -> null;
		};
	}

	/** @return	How to call the individual with the identifier, see {@link #label(FLEFRecord)}. */
	public String label(final String individualId){
		return (individualId != null? label(model.getRecordById(individualId)): null);
	}

	/**
	 * @param record	The record the text belongs to.
	 * @param text	A free text of the record (a note, a transcription, a description).
	 * @return	The text if it may be given, {@code null} if not: the record is not {@link Exposure#VISIBLE}, or the text goes outside and
	 * 	the user did not allow free text.
	 */
	public String freeText(final FLEFRecord record, final String text){
		if(text == null || exposure(record) != Exposure.VISIBLE)
			return null;
		return (scope == AiScope.LOCAL_ONLY || allowFreeText? text: null);
	}

}
