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
package io.github.mtrevisan.familylegacy.ai.assistant;

import java.util.List;


/**
 * A message of the conversation, in the form that all the providers share.
 *
 * @param role	Who says it.
 * @param text	What it says ({@code null} for an assistant message that only calls tools).
 * @param calls	The tools an assistant message calls.
 * @param callId	For a tool message: the call it answers.
 */
record Message(Role role, String text, List<ToolCall> calls, String callId){

	enum Role{USER, ASSISTANT, TOOL}


	static Message user(final String text){
		return new Message(Role.USER, text, List.of(), null);
	}

	static Message assistant(final String text, final List<ToolCall> calls){
		return new Message(Role.ASSISTANT, text, List.copyOf(calls), null);
	}

	static Message tool(final String callId, final String text){
		return new Message(Role.TOOL, text, List.of(), callId);
	}

}
