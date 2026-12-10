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
package io.github.mtrevisan.familylegacy.reports;

import io.github.mtrevisan.familylegacy.privacy.PrivacyPolicy;
import io.github.mtrevisan.familylegacy.reports.i18n.ReportLanguage;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.util.HashSet;
import java.util.Set;


/** What a new report type or a new option has to provide, and nothing else, is checked here. */
class ReportDefinitionsTest{

	@Test
	void everyReportTypeHasItsDefinition(){
		for(final ReportType type : ReportType.values()){
			final ReportDefinition definition = type.definition();

			Assertions.assertNotNull(definition, type.name());
			Assertions.assertNotNull(definition.generator(), type.name());
			Assertions.assertNotNull(definition.subject(), type.name());
			//the options that mean nothing are told with no subject chosen yet
			final Set<ReportOption> notApplicable = definition.notApplicable().of(type, null);
			Assertions.assertNotNull(notApplicable, type.name());
		}
	}

	@Test
	void aReportOfTheWholeFileHasNoSubject(){
		Assertions.assertTrue(ReportType.FAMILY_BOOK.isGlobal());
		Assertions.assertTrue(ReportType.DATABASE_SUMMARY.isGlobal());
		Assertions.assertFalse(ReportType.KINSHIP.isGlobal());
		Assertions.assertEquals(ReportSubject.ANY_RECORD, ReportType.BIBLIOGRAPHY.subject());
	}

	@Test
	void everySettingOfTheConfigurationIsAnOptionAndViceVersa(){
		final Set<String> notOptions = Set.of("language", "privacyPolicy", "livingPrivacy");
		final Set<String> components = new HashSet<>();
		for(final RecordComponent component : ReportConfig.class.getRecordComponents())
			components.add(component.getName());

		for(final ReportOption option : ReportOption.values())
			Assertions.assertTrue(components.contains(option.componentName()), option.name());
		for(final String name : components)
			if(!notOptions.contains(name))
				Assertions.assertNotNull(ReportOption.ofComponent(name), name);
	}

	@Test
	void theDefaultsAndTheUniformConfigurationsAreBuiltFromTheOptions(){
		final ReportConfig defaults = ReportConfig.defaults();
		final ReportConfig on = ReportConfig.uniform(true, ReportLanguage.ENGLISH, PrivacyPolicy.HIDE_CONFIDENTIAL);

		for(final ReportOption option : ReportOption.values()){
			Assertions.assertEquals(option.defaultValue(), option.valueIn(defaults), option.name());
			Assertions.assertEquals(option.uniformValue(true), option.valueIn(on), option.name());
		}
	}

}
