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
package io.github.mtrevisan.familylegacy.quickentry;

import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.RecordLookup;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;


/**
 * Finds the individuals of a file that have the name that a form says, so that a person met again (the father of two children baptized one
 * after the other) is offered, not created twice. Only the whole name counts (case, accents and extra spaces ignored): a name that only
 * begins like the one typed is not a candidate. The user always decides.
 */
public final class IndividualLookup{

	private IndividualLookup(){}


	/**
	 * @param model	The model.
	 * @param name	The name that was typed.
	 * @param limit	The maximum number of individuals to return.
	 * @return	The individuals with a name that is the same as the one typed, in the order of the file (empty if the name is empty).
	 */
	public static List<FLEFRecord> find(final RecordLookup model, final ParsedName name, final int limit){
		final String key = NameLookup.fold(name != null? name.fullName(): null);
		if(key.isEmpty() || limit <= 0)
			return List.of();

		final List<FLEFRecord> found = new ArrayList<>();
		for(final FLEFRecord individual : model.getRecordsByType(IndividualReader.TYPE)){
			for(final String candidate : IndividualReader.extractFullNames(individual))
				if(StringUtils.isNotBlank(candidate) && key.equals(NameLookup.fold(candidate))){
					found.add(individual);
					break;
				}
			if(found.size() >= limit)
				break;
		}
		return List.copyOf(found);
	}

}
