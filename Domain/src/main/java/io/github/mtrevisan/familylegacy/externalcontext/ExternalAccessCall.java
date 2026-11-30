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
package io.github.mtrevisan.familylegacy.externalcontext;

import java.time.Instant;
import java.util.List;


/**
 * One call that a program outside the application made to the server of the file, as the user sees it in the log: what was asked, about
 * which records, whether it worked. The content of the answer is not kept.
 *
 * @param time	When the call was made.
 * @param tool	The tool (or the method) that was called.
 * @param arguments	The arguments as they were sent, cut if long.
 * @param recordIds	The records the call asked about.
 * @param ok	Whether the call was answered.
 * @param message	Why not, if it was not; empty otherwise.
 * @param millis	How long it took.
 */
public record ExternalAccessCall(Instant time, String tool, String arguments, List<String> recordIds, boolean ok, String message,
		long millis){

	public ExternalAccessCall{
		recordIds = List.copyOf(recordIds);
	}

}
