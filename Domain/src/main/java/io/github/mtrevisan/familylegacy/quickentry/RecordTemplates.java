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

import io.github.mtrevisan.familylegacy.io.model.readers.EventParticipationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import io.github.mtrevisan.familylegacy.preferences.AppPreferences;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;


/**
 * The kinds of record that the form of a register offers: the common ones that the program knows, and the ones of the user.
 * <p>
 * The user adds a kind (or replaces a common one, by using its id) in the file {@code record-forms.properties}, in the folder of the
 * preferences. The file is a Java properties file; for each kind {@code <id>}:
 * <pre>
 * form.&lt;id&gt;.name=School                      (the name shown; optional)
 * form.&lt;id&gt;.event=education                  (the type of the event, required)
 * form.&lt;id&gt;.union=spouse                      (the relationship of the first two principals; optional)
 * form.&lt;id&gt;.slots=child,teacher           (the people the document names, in order, required)
 * form.&lt;id&gt;.slot.&lt;key&gt;.role=principal         (the role of the person in the event; default principal)
 * form.&lt;id&gt;.slot.&lt;key&gt;.label=Communicando    (the text shown; optional)
 * form.&lt;id&gt;.slot.&lt;key&gt;.sex=male|female|unknown (default unknown)
 * form.&lt;id&gt;.slot.&lt;key&gt;.rows=2                (how many people are offered at first; default 1)
 * form.&lt;id&gt;.slot.&lt;key&gt;.repeatable=true       (more people can be added; default false)
 * form.&lt;id&gt;.slot.&lt;key&gt;.parents=true          (the document names the father and the mother; default false)
 * form.&lt;id&gt;.slot.&lt;key&gt;.age=true              (the document says the age; default false)
 * form.&lt;id&gt;.slot.&lt;key&gt;.occupation=true       (the document says the occupation; default false)
 * form.&lt;id&gt;.slot.&lt;key&gt;.relation=true         (the document says the relation to the head of the household; default false)
 * </pre>
 * A kind that is wrong (no event, no slot) is left out.
 */
public final class RecordTemplates{

	/** The name of the file of the user, in the folder of the preferences. */
	public static final String FILE_NAME = "record-forms.properties";

	private static final String PREFIX = "form.";
	private static final String SLOT = ".slot.";


	private RecordTemplates(){}


	/** @return	The common kinds of record: birth, marriage, death, burial and census (a household). */
	public static List<RecordTemplate> builtIn(){
		return List.of(
			new RecordTemplate("birth", null, EventReader.ENUM_TYPE_BIRTH, null, List.of(
				slot("child", EventParticipationReader.ENUM_ROLE_PRINCIPAL, SexType.UNKNOWN, 1, false, true, false, false),
				slot("informant", EventParticipationReader.ENUM_ROLE_INFORMANT, SexType.UNKNOWN, 1, false, false, true, true),
				slot("midwife", EventParticipationReader.ENUM_ROLE_MIDWIFE, SexType.FEMALE, 1, false, false, false, false),
				slot("witness", EventParticipationReader.ENUM_ROLE_WITNESS, SexType.UNKNOWN, 2, true, false, true, true))),
			new RecordTemplate("marriage", null, EventReader.ENUM_TYPE_MARRIAGE, RelationshipReader.ENUM_TYPE_SPOUSE, List.of(
				slot("groom", EventParticipationReader.ENUM_ROLE_PRINCIPAL, SexType.MALE, 1, false, true, true, true),
				slot("bride", EventParticipationReader.ENUM_ROLE_PRINCIPAL, SexType.FEMALE, 1, false, true, true, true),
				slot("witness", EventParticipationReader.ENUM_ROLE_WITNESS, SexType.UNKNOWN, 2, true, false, true, true),
				slot("officiant", EventParticipationReader.ENUM_ROLE_OFFICIANT, SexType.UNKNOWN, 1, false, false, false, false))),
			new RecordTemplate("death", null, EventReader.ENUM_TYPE_DEATH, null, List.of(
				slot("deceased", EventParticipationReader.ENUM_ROLE_PRINCIPAL, SexType.UNKNOWN, 1, false, true, true, true),
				slot("informant", EventParticipationReader.ENUM_ROLE_INFORMANT, SexType.UNKNOWN, 2, true, false, true, true))),
			new RecordTemplate("burial", null, EventReader.ENUM_TYPE_BURIAL, null, List.of(
				slot("deceased", EventParticipationReader.ENUM_ROLE_PRINCIPAL, SexType.UNKNOWN, 1, false, true, true, true),
				slot("officiant", EventParticipationReader.ENUM_ROLE_OFFICIANT, SexType.MALE, 1, false, false, false, false))),
			new RecordTemplate("census", null, EventReader.ENUM_TYPE_CENSUS, null, List.of(
				new RecordTemplate.Slot("member", null, EventParticipationReader.ENUM_ROLE_PRINCIPAL, SexType.UNKNOWN, 4, true, false, true,
					true, true))));
	}

	/** @return	The common kinds and the ones in the file of the user (a kind of the user replaces a common one with the same id). */
	public static List<RecordTemplate> all(){
		final Path file = AppPreferences.filePath()
			.resolveSibling(FILE_NAME);
		return load(file);
	}

	/**
	 * @param file	The file of the user (it does not need to exist).
	 * @return	The common kinds and the ones in the file (a kind of the user replaces a common one with the same id).
	 */
	public static List<RecordTemplate> load(final Path file){
		if(file == null || !Files.isRegularFile(file))
			return builtIn();

		final Properties properties = new Properties();
		try(final InputStream stream = Files.newInputStream(file);
				final Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)){
			properties.load(reader);
		}
		catch(final IOException | IllegalArgumentException e){
			return builtIn();
		}
		return merge(builtIn(), parse(properties));
	}

	/**
	 * @param properties	The properties of the file of the user.
	 * @return	The kinds of record they describe, in alphabetical order of the ids (the wrong ones are left out).
	 */
	public static List<RecordTemplate> parse(final Properties properties){
		final List<String> ids = new ArrayList<>();
		for(final String key : properties.stringPropertyNames())
			if(key.startsWith(PREFIX) && key.endsWith(".event")){
				final String id = key.substring(PREFIX.length(), key.length() - ".event".length());
				if(isId(id))
					ids.add(id);
			}
		ids.sort(null);

		final List<RecordTemplate> templates = new ArrayList<>();
		for(final String id : ids){
			final RecordTemplate template = parse(properties, id);
			if(template != null)
				templates.add(template);
		}
		return templates;
	}

	private static RecordTemplate parse(final Properties properties, final String id){
		final String base = PREFIX + id;
		final String event = StringUtils.trimToNull(properties.getProperty(base + ".event"));
		final String[] keys = StringUtils.split(StringUtils.defaultString(properties.getProperty(base + ".slots")), ',');
		if(event == null || keys == null || keys.length == 0)
			return null;

		final List<RecordTemplate.Slot> slots = new ArrayList<>(keys.length);
		for(final String rawKey : keys){
			final String key = rawKey.trim();
			if(!isId(key))
				continue;

			final String slotBase = base + SLOT + key;
			slots.add(new RecordTemplate.Slot(key, StringUtils.trimToNull(properties.getProperty(slotBase + ".label")),
				StringUtils.defaultIfBlank(StringUtils.trimToNull(properties.getProperty(slotBase + ".role")),
					EventParticipationReader.ENUM_ROLE_PRINCIPAL),
				SexType.fromRaw(properties.getProperty(slotBase + ".sex")), integer(properties.getProperty(slotBase + ".rows")),
				bool(properties.getProperty(slotBase + ".repeatable")), bool(properties.getProperty(slotBase + ".parents")),
				bool(properties.getProperty(slotBase + ".age")), bool(properties.getProperty(slotBase + ".occupation")),
				bool(properties.getProperty(slotBase + ".relation"))));
		}
		if(slots.isEmpty())
			return null;

		return new RecordTemplate(id, StringUtils.trimToNull(properties.getProperty(base + ".name")), event,
			StringUtils.trimToNull(properties.getProperty(base + ".union")), slots);
	}

	private static List<RecordTemplate> merge(final List<RecordTemplate> common, final List<RecordTemplate> user){
		final List<RecordTemplate> all = new ArrayList<>(common);
		for(final RecordTemplate template : user){
			final int index = indexOf(all, template.id());
			if(index >= 0)
				all.set(index, template);
			else
				all.add(template);
		}
		return List.copyOf(all);
	}

	private static int indexOf(final List<RecordTemplate> templates, final String id){
		for(int i = 0; i < templates.size(); i ++)
			if(Strings.CI.equals(templates.get(i).id(), id))
				return i;
		return -1;
	}

	/** @return	Whether the text can be an identifier: lower case letters, digits and underscores, not starting with a digit. */
	static boolean isId(final String text){
		if(StringUtils.isEmpty(text) || Character.isDigit(text.charAt(0)))
			return false;

		for(int i = 0; i < text.length(); i ++){
			final char c = text.charAt(i);
			if(!(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_'))
				return false;
		}
		return true;
	}

	private static boolean bool(final String text){
		return "true".equals(StringUtils.lowerCase(StringUtils.trim(text), Locale.ROOT));
	}

	private static int integer(final String text){
		final String trimmed = StringUtils.trim(text);
		return (StringUtils.isNumeric(trimmed) && trimmed.length() < 3? Integer.parseInt(trimmed): 1);
	}

	private static RecordTemplate.Slot slot(final String key, final String role, final SexType sex, final int rows, final boolean repeatable,
			final boolean parents, final boolean age, final boolean occupation){
		return new RecordTemplate.Slot(key, null, role, sex, rows, repeatable, parents, age, occupation);
	}

}
