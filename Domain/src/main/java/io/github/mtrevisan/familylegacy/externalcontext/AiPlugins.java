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

import io.github.mtrevisan.familylegacy.util.PluginLoader;


/**
 * Where the plugins of the AI layer are read from: the jars {@code ai-*.jar} of the plugins directory, all by the same class loader (a
 * plugin may use the classes of another: the server of the MCP uses the ones that make the context).
 */
final class AiPlugins{

	private static final String PLUGIN_PREFIX = "ai-";


	private AiPlugins(){}


	/** @return	The class loader of the AI plugins, {@code null} if there is none (no plugins directory, or no jar). */
	static ClassLoader classLoader(){
		return Holder.LOADER;
	}


	private static final class Holder{

		private static final ClassLoader LOADER = PluginLoader.classLoader(PLUGIN_PREFIX, "ai-plugins", AiPlugins.class.getClassLoader());


		private Holder(){}

	}

}
