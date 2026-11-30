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
package io.github.mtrevisan.familylegacy.ui.assistant;

import io.github.mtrevisan.familylegacy.externalcontext.ContextKind;
import io.github.mtrevisan.familylegacy.externalcontext.ContextProvider;
import io.github.mtrevisan.familylegacy.externalcontext.ContextProviders;
import io.github.mtrevisan.familylegacy.externalcontext.ContextRequest;
import io.github.mtrevisan.familylegacy.externalcontext.ContextResult;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;


/**
 * The plugin that makes the context for an AI, read from its jar as the application reads it: found, and working with the classes of the
 * application. Skipped if the jar is not built (the plugin is optional: without it the application has no AI features, and that is fine).
 */
class AiContextPluginTest{

	private static final Path JAR = Path.of("plugins", "ai-context.jar");


	@Test
	void theInstalledPluginIsFoundAndMakesAContext(){
		Assumptions.assumeTrue(Files.exists(JAR), "The plugin is not built: " + JAR.toAbsolutePath());

		final List<ContextProvider> providers = ContextProviders.available();
		Assertions.assertEquals(List.of("ai-context"), providers.stream()
			.map(ContextProvider::id)
			.toList());

		final ContextResult result = providers.getFirst().build(new ContextRequest(new FLEFParser().parse("""
			individual I1 {
				name.part {
					type given
					value Anna
				}
			}
			event E1 {
				type death
				date.value.point.value.full_date 1850-01-01
			}
			event_participation EP1 {
				event E1
				participant.individual I1
				role principal
			}
			"""), ContextKind.PERSON, "I1", true, false, 0, List.of(), LocalDate.of(2026, 11, 30)));

		Assertions.assertTrue(result.isAvailable(), result.problem());
		Assertions.assertTrue(result.markdown().contains("Anna (flef:I1)"), result.markdown());
		Assertions.assertTrue(result.markdown().contains("death"), result.markdown());
	}

}
