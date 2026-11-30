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
package io.github.mtrevisan.familylegacy.ai.mcp;

import io.github.mtrevisan.familylegacy.ai.privacy.AiPrivacyGate;
import io.github.mtrevisan.familylegacy.ai.privacy.AiScope;
import io.github.mtrevisan.familylegacy.ai.privacy.Exposure;
import io.github.mtrevisan.familylegacy.events.EventHelper;
import io.github.mtrevisan.familylegacy.events.EventSummary;
import io.github.mtrevisan.familylegacy.externalcontext.ContextFinding;
import io.github.mtrevisan.familylegacy.externalcontext.ProposalSink;
import io.github.mtrevisan.familylegacy.individual.IndividualIndex;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateNormalizer;
import io.github.mtrevisan.familylegacy.io.model.readers.date.JulianDay;
import io.github.mtrevisan.familylegacy.io.model.readers.date.TemporalSpan;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.privacy.PrivacyExporter;
import io.github.mtrevisan.familylegacy.privacy.PrivacyPolicy;
import org.apache.commons.lang3.StringUtils;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;


/**
 * What the tools need of one copy of the file, made once for the copy (the file may change; the copy never does): the privacy gate, the
 * index of the individuals, the copy without the people who may be living and without what is restricted (the only one a search may
 * look at, so that a search cannot tell whether a living person has a name), and the findings of the assistant.
 */
final class McpSession{

	private final FLEFModel model;
	private final boolean allowFreeText;
	private final AiScope scope;
	private final AiPrivacyGate gate;
	private final IndividualIndex index;
	private final Supplier<List<ContextFinding>> findingsSupplier;
	private final ProposalSink proposals;
	private FLEFModel searchable;
	private List<ContextFinding> findings;


	McpSession(final FLEFModel model, final boolean allowFreeText, final Supplier<List<ContextFinding>> findings,
			final ProposalSink proposals){
		this(model, AiScope.EXTERNAL, allowFreeText, findings, proposals);
	}

	McpSession(final FLEFModel model, final AiScope scope, final boolean allowFreeText, final Supplier<List<ContextFinding>> findings,
			final ProposalSink proposals){
		this.model = model;
		this.scope = scope;
		this.allowFreeText = allowFreeText;
		gate = new AiPrivacyGate(model, scope, allowFreeText, LocalDate.now());
		index = new IndividualIndex(model);
		findingsSupplier = findings;
		this.proposals = proposals;
	}


	FLEFModel model(){
		return model;
	}

	/** @return	Where the proposals go, {@code null} if the application has no inbox. */
	ProposalSink proposals(){
		return proposals;
	}

	/** @return	Whether what is given goes outside this computer (the living are masked) or stays on it. */
	boolean external(){
		return (scope == AiScope.EXTERNAL);
	}

	boolean allowFreeText(){
		return allowFreeText;
	}

	AiPrivacyGate gate(){
		return gate;
	}

	IndividualIndex index(){
		return index;
	}

	/** @return	The copy of the file that a search may look at: without the people who may be living, what is restricted or confidential. */
	synchronized FLEFModel searchable(){
		if(searchable == null){
			searchable = PrivacyExporter.filter(model, PrivacyPolicy.HIDE_RESTRICTED_AND_CONFIDENTIAL)
				.model();
			//the tags are not in the file: they belong to the application, and are of the records that are there
			searchable.tags().replaceAll(model.tags().snapshot());
		}
		return searchable;
	}

	/** @return	The findings of the assistant about this copy. */
	synchronized List<ContextFinding> findings(){
		if(findings == null){
			List<ContextFinding> computed;
			try{
				computed = findingsSupplier.get();
			}
			catch(final RuntimeException e){
				computed = List.of();
			}
			findings = (computed != null? computed: List.of());
		}
		return findings;
	}


	/** @return	How the record is called in a list, without naming anybody who may not be named. */
	String summary(final FLEFRecord record){
		if(IndividualReader.isOfType(record))
			return gate.label(record);
		if(EventReader.isOfType(record)){
			final List<String> parts = new ArrayList<>();
			parts.add(EventHelper.eventType(record));
			final String date = EventHelper.eventDateRaw(record);
			if(StringUtils.isNotBlank(date))
				parts.add(date);
			final String place = EventSummary.placeName(record, model);
			if(StringUtils.isNotBlank(place))
				parts.add(place);
			return String.join(", ", parts);
		}
		if(SourceReader.isOfType(record))
			return StringUtils.defaultIfBlank(FLEFRecordHelper.getChildValue(record, SourceReader.TAG_TITLE + "." + SourceReader.TAG_TITLE_VALUE),
				record.getId());
		final String name = FLEFRecordHelper.getChildValue(record, "name.value");
		return (StringUtils.isNotBlank(name)? name: record.getTag().toLowerCase(Locale.ROOT) + " " + record.getId());
	}

	/** @return	The years the individual lived as far as the events that may be given say, e.g. {@code 1780–1840}; empty if unknown. */
	String lifespan(final String individualId){
		final Integer birth = vitalYear(individualId, EventReader.ENUM_TYPE_BIRTH);
		final Integer death = vitalYear(individualId, EventReader.ENUM_TYPE_DEATH);
		if(birth == null && death == null)
			return StringUtils.EMPTY;
		return (birth != null? birth.toString(): "?") + "–" + (death != null? death.toString(): StringUtils.EMPTY);
	}

	private Integer vitalYear(final String individualId, final String type){
		for(final FLEFRecord event : index.principalEvents(individualId))
			if(type.equalsIgnoreCase(EventHelper.eventType(event)) && gate.exposure(event) == Exposure.VISIBLE){
				final Integer year = yearOf(event);
				if(year != null)
					return year;
			}
		return null;
	}

	/** @return	The year of the event, {@code null} if its date is missing or invalid. */
	Integer yearOf(final FLEFRecord event){
		final FLEFRecord date = FLEFRecordHelper.findChild(event, EventReader.TAG_DATE);
		if(date == null)
			return null;

		try{
			final TemporalSpan span = DateNormalizer.normalize(date);
			return JulianDay.toGregorian(span.representativeDate().jdn())[0];
		}
		catch(final IllegalArgumentException | DateTimeException ignored){
			return null;
		}
	}

}
