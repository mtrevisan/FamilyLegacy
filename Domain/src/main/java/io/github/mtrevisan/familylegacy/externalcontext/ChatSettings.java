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


/**
 * What the user chose for a conversation.
 *
 * @param providerId	The provider.
 * @param endpoint	The address of the service.
 * @param model	The model.
 * @param apiKey	The API key, {@code null} if the provider needs none. It is never written in the file, in its metadata nor in a log.
 * @param allowFreeText	Whether the free text (notes, descriptions) may go to a service outside this computer.
 */
public record ChatSettings(String providerId, String endpoint, String model, String apiKey, boolean allowFreeText){

	@Override
	public String toString(){
		//the key is a secret: it must not end in a log by mistake
		return "ChatSettings[provider=" + providerId + ", endpoint=" + endpoint + ", model=" + model + ", key=" + (apiKey != null? "set": "none") + "]";
	}

}
