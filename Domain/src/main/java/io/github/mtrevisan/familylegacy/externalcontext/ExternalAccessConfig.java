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

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;


/**
 * How a server that lets programs outside the application read the file is started.
 *
 * @param port	The port on the loopback address; 0 for one that is free.
 * @param token	The secret the programs must send; whoever does not know it is refused.
 * @param allowFreeText	Whether the notes and the other free text may be given (the living are never given, whatever this says).
 * @param model	Gives a copy of the file that nobody changes (so that it can be read from any thread without stopping the user); the server
 * 	asks for it at every call, and the application keeps the same copy until the file changes.
 * @param findings	Gives the findings of the Research Assistant about that copy (the application computes them once for each copy).
 * @param listener	Told about every call, to keep the log and the count the user sees.
 * @param proposals	Where the program may put a suggestion for the user to review, {@code null} if there is no inbox (the program then only reads).
 */
public record ExternalAccessConfig(int port, String token, boolean allowFreeText, Supplier<FLEFModel> model,
		Supplier<List<ContextFinding>> findings, Consumer<ExternalAccessCall> listener, ProposalSink proposals){

	public ExternalAccessConfig{
		if(token == null || token.length() < 16)
			throw new IllegalArgumentException("The token must be at least 16 characters");
		if(port < 0 || port > 65535)
			throw new IllegalArgumentException("Not a port: " + port);
	}

}
