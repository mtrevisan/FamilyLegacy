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
package io.github.mtrevisan.familylegacy.io.model.readers.date;

import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;


/**
 * The order of the two ends of a validity ({@code valid_from} and {@code valid_to}): the end must not be before the start. The days are
 * compared, whatever the calendar and the precision of the dates (a date that cannot be read is not judged), as the validator does.
 */
public final class ValidityOrder{

	private ValidityOrder(){}


	/**
	 * @param from	The {@code valid_from} structure, may be {@code null}.
	 * @param to	The {@code valid_to} structure, may be {@code null}.
	 * @return	Whether every day that the end may stand for is before every day that the start may stand for.
	 */
	public static boolean isReversed(final FLEFRecord from, final FLEFRecord to){
		if(from == null || to == null)
			return false;

		try{
			final DateRange validFrom = DateRange.of(DateNormalizer.normalize(from));
			final DateRange validTo = DateRange.of(DateNormalizer.normalize(to));
			return (validFrom != null && validTo != null && validTo.isBefore(validFrom));
		}
		catch(final RuntimeException ignored){
			//a date that cannot be normalized is checked where it is edited, not here
			return false;
		}
	}

	/**
	 * Puts the two ends of the validity of the record in order: if the end is before the start, the two dates exchange their roles.
	 *
	 * @param parent	The record that holds the validity.
	 * @param fromTag	The tag of the start.
	 * @param toTag	The tag of the end.
	 * @return	Whether the dates were exchanged.
	 */
	public static boolean swapIfReversed(final FLEFRecord parent, final String fromTag, final String toTag){
		final FLEFRecord from = FLEFRecordHelper.findChild(parent, fromTag);
		final FLEFRecord to = FLEFRecordHelper.findChild(parent, toTag);
		if(!isReversed(from, to))
			return false;

		from.setTag(toTag);
		to.setTag(fromTag);
		return true;
	}

}
