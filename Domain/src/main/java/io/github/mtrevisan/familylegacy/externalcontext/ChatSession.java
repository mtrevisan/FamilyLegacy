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

import java.util.List;


/** A conversation with a provider, about one file. */
public interface ChatSession{

	/** @return	The provider of the conversation. */
	ChatProviderInfo provider();

	/**
	 * @param question	What the user would ask.
	 * @return	Exactly what would be sent to the provider for that question (the instructions, the tools, the conversation so far and the
	 * 	question), without the key: the user sees what leaves before it does. Of the answers of the tools, that come after, only the kind is said.
	 */
	String preview(String question);

	/**
	 * Asks a question. It blocks until the answer comes (the tools it calls run in the meantime), so it is not for the event thread.
	 *
	 * @param question	The question.
	 * @return	The answer.
	 * @throws ChatException	If the provider could not answer, or the user cancelled.
	 */
	ChatReply ask(String question) throws ChatException;

	/**
	 * Runs a search of the file without the model (the user edited the query the model had written).
	 *
	 * @param queryJson	The query, as the tool {@code search} takes it.
	 * @return	The records found.
	 */
	List<ChatLink> search(String queryJson);

	/** Stops the request that is going on: {@link #ask(String)} ends with a {@link ChatException}. */
	void cancel();

	/** @return	What the conversation has used. */
	ChatUsage usage();

	/** Forgets the conversation (the usage stays: it is of the session). */
	void reset();

}
