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
package io.github.mtrevisan.familylegacy.quickentry;

import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;


class RecordTemplatesTest{

	@Test
	void theCommonKindsAreThereAndAreWellFormed(){
		final List<RecordTemplate> templates = RecordTemplates.builtIn();

		Assertions.assertEquals(List.of("birth", "marriage", "death", "burial", "census"), templates.stream()
			.map(RecordTemplate::id)
			.toList());
		for(final RecordTemplate template : templates){
			Assertions.assertTrue(RecordTemplates.isId(template.id()));
			Assertions.assertFalse(template.slots().isEmpty());
			//the first person is the subject of the event
			Assertions.assertTrue(RecordTemplate.isPrincipal(template.slots().getFirst()));
		}
		final RecordTemplate marriage = templates.get(1);
		Assertions.assertEquals("spouse", marriage.unionType());
		Assertions.assertEquals(SexType.MALE, marriage.slots().get(0).sex());
		Assertions.assertEquals(SexType.FEMALE, marriage.slots().get(1).sex());
		//a census is a household: its people say how they are related to the head
		final RecordTemplate census = templates.get(4);
		Assertions.assertTrue(census.isHousehold());
		Assertions.assertTrue(census.slots().getFirst().relation());
		Assertions.assertTrue(census.slots().getFirst().repeatable());
		Assertions.assertFalse(marriage.isHousehold());
	}

	@Test
	void aKindOfTheUserIsReadFromTheProperties(){
		final Properties properties = new Properties();
		properties.setProperty("form.school.name", "School");
		properties.setProperty("form.school.event", "education");
		properties.setProperty("form.school.slots", "child, teacher");
		properties.setProperty("form.school.slot.child.role", "principal");
		properties.setProperty("form.school.slot.child.parents", "true");
		properties.setProperty("form.school.slot.child.age", "TRUE");
		properties.setProperty("form.school.slot.teacher.role", "officiant");
		properties.setProperty("form.school.slot.teacher.sex", "male");
		properties.setProperty("form.school.slot.teacher.rows", "3");
		properties.setProperty("form.school.slot.teacher.repeatable", "true");
		//no event, no slot: left out
		properties.setProperty("form.broken.event", "x");
		properties.setProperty("form.empty.event", "x");
		properties.setProperty("form.empty.slots", "");
		properties.setProperty("form.Bad Id.event", "x");

		final List<RecordTemplate> templates = RecordTemplates.parse(properties);

		Assertions.assertEquals(1, templates.size());
		final RecordTemplate school = templates.getFirst();
		Assertions.assertEquals("School", school.name());
		Assertions.assertEquals("education", school.eventType());
		Assertions.assertNull(school.unionType());
		Assertions.assertEquals(2, school.slots().size());
		final RecordTemplate.Slot child = school.slots().get(0);
		Assertions.assertTrue(child.parents());
		Assertions.assertTrue(child.age());
		Assertions.assertFalse(child.occupation());
		Assertions.assertEquals(1, child.rows());
		final RecordTemplate.Slot teacher = school.slots().get(1);
		Assertions.assertEquals("officiant", teacher.role());
		Assertions.assertEquals(SexType.MALE, teacher.sex());
		Assertions.assertEquals(3, teacher.rows());
		Assertions.assertTrue(teacher.repeatable());
	}

	@Test
	void theFileOfTheUserAddsKindsAndReplacesTheCommonOnes(@TempDir final Path folder) throws IOException{
		final Path file = folder.resolve(RecordTemplates.FILE_NAME);
		Files.writeString(file, """
			form.birth.event=custom_birth
			form.birth.slots=child
			form.census.event=census
			form.census.slots=head
			""", StandardCharsets.UTF_8);

		final List<RecordTemplate> templates = RecordTemplates.load(file);

		//the kind of the user replaces the common one with the same id
		Assertions.assertEquals(5, templates.size());
		Assertions.assertEquals("custom_birth", templates.getFirst().eventType());
		Assertions.assertEquals("census", templates.getLast().id());
		//no file, or an unreadable one: the common kinds
		Assertions.assertEquals(5, RecordTemplates.load(folder.resolve("missing.properties")).size());
		Assertions.assertEquals(5, RecordTemplates.load(null).size());
	}

	@ParameterizedTest
	@CsvSource({
		"Page 45, Page 46",
		"'Page: 45, Entry: 12', 'Page: 45, Entry: 13'",
		"entry 007, entry 008",
		"p. 99, p. 100",
		"Entry 12 bis, Entry 13 bis",
		"no number, no number",
		"'', ''",
		"12345678901, 12345678901"})
	void aLocatorGoesOneStepOn(final String locator, final String expected){
		Assertions.assertEquals(expected, LocatorStepper.next(locator));
	}

}
