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
import java.util.function.Supplier;


/**
 * The built-in assistant: a conversation with a provider of an AI model, in which the model reads the file through the same tools as the
 * ones of the server (the application does not know any provider: this is an optional plugin).
 */
public interface ChatService{

	/** @return	The providers the user can choose from. */
	List<ChatProviderInfo> providers();

	/**
	 * @param settings	What the user chose.
	 * @param model	The file.
	 * @param findings	The findings of the assistant about the file.
	 * @param proposals	Where the proposals go, {@code null} if there is no inbox.
	 * @return	A conversation.
	 * @throws ChatException	If the settings are not usable (a provider that does not exist, no key, a wrong address).
	 */
	ChatSession open(ChatSettings settings, FLEFModel model, Supplier<List<ContextFinding>> findings, ProposalSink proposals) throws ChatException;

}
