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
package io.github.mtrevisan.familylegacy.exporter;

import io.github.mtrevisan.familylegacy.io.model.readers.ConclusionReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ContextImpactReader;
import io.github.mtrevisan.familylegacy.io.model.readers.CulturalNormReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.GroupReader;
import io.github.mtrevisan.familylegacy.io.model.readers.HistoricEventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IdentityHypothesisReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.MediaReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RepositoryReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ResearchActivityReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ResearchQuestionReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ResearchTaskReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;


/** The kinds of record an export summary counts, in the order it lists them. */
public enum ExportCategory{

	INDIVIDUALS("individuals", IndividualReader.TYPE, true),
	/** The families, that the export derives from the relationships: the total is told by the exporter, not counted in the model. */
	FAMILIES("families", null, true),
	GROUPS("groups", GroupReader.TYPE, true),
	PLACES("places", PlaceReader.TYPE, true),
	EVENTS("events", EventReader.TYPE, true),
	SOURCES("sources", SourceReader.TYPE, true),
	REPOSITORIES("repositories", RepositoryReader.TYPE, true),
	MEDIA("media", MediaReader.TYPE, true),
	RESEARCH_QUESTIONS("research_questions", ResearchQuestionReader.TYPE, false),
	RESEARCH_ACTIVITIES("research_activities", ResearchActivityReader.TYPE, false),
	RESEARCH_TASKS("research_tasks", ResearchTaskReader.TYPE, false),
	CONCLUSIONS("conclusions", ConclusionReader.TYPE, false),
	IDENTITY_HYPOTHESES("identity_hypotheses", IdentityHypothesisReader.TYPE, false),
	HISTORIC_EVENTS("historic_events", HistoricEventReader.TYPE, false),
	CULTURAL_NORMS("cultural_norms", CulturalNormReader.TYPE, false),
	CONTEXT_IMPACTS("context_impacts", ContextImpactReader.TYPE, false);


	private final String key;
	private final String recordType;
	private final boolean supported;


	ExportCategory(final String key, final String recordType, final boolean supported){
		this.key = key;
		this.recordType = recordType;
		this.supported = supported;
	}


	/** @return	The I18N key of the name of the category. */
	public String labelKey(){
		return "export.category." + key;
	}

	/** @return	The type of the records of the category, {@code null} if they are not records of the model. */
	public String recordType(){
		return recordType;
	}

	/** @return	Whether the formats of the exchange (GEDCOM, Gramps) have an equivalent of the records of the category. */
	public boolean isSupported(){
		return supported;
	}

}
