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
import org.apache.commons.lang3.StringUtils;

import java.util.List;


/**
 * One kind of record of a register (a birth, a marriage, a burial...): the type of the event it writes, and the people the document
 * names, each with the role it has in the event. It is the description of a form (see {@link RecordEntry}); the program has the common
 * kinds ({@link RecordTemplates#builtIn()}) and the user can add the ones of the archive ({@link RecordTemplates#load}).
 *
 * @param id	The identifier of the kind (lower case letters, digits and underscores).
 * @param name	The name shown to the user, {@code null} to use the translated name of the id.
 * @param eventType	The type of the event that the record is about (a type of the protocol or a text of the user).
 * @param unionType	The type of the relationship that links the first two principals ({@code marriage} records: {@code spouse}),
 * 	{@code null} if the record has none.
 * @param slots	The people the record names, in the order the document prints them.
 */
public record RecordTemplate(String id, String name, String eventType, String unionType, List<Slot> slots){

	/**
	 * A person that the record names.
	 *
	 * @param key	The identifier of the slot, inside the kind of record.
	 * @param label	The text shown to the user, {@code null} to use the translated label of the key.
	 * @param role	The role of the person in the event ({@code principal}, {@code informant}, {@code witness}...), or any text.
	 * @param sex	The sex that is expected ({@link SexType#UNKNOWN} if none).
	 * @param rows	How many people of this slot the form offers at first (more can be added if the slot is repeatable).
	 * @param repeatable	Whether the document may name more than {@code rows} people with this role (the witnesses).
	 * @param parents	Whether the document names the parents of the person (father and mother).
	 * @param age	Whether the document says the age of the person.
	 * @param occupation	Whether the document says the occupation of the person.
	 * @param relation	Whether the document says how the person is related to the head of the household (a census).
	 */
	public record Slot(String key, String label, String role, SexType sex, int rows, boolean repeatable, boolean parents, boolean age,
			boolean occupation, boolean relation){

		public Slot{
			sex = (sex != null? sex: SexType.UNKNOWN);
			rows = Math.max(1, rows);
		}

		public Slot(final String key, final String label, final String role, final SexType sex, final int rows, final boolean repeatable,
				final boolean parents, final boolean age, final boolean occupation){
			this(key, label, role, sex, rows, repeatable, parents, age, occupation, false);
		}

	}


	public RecordTemplate{
		slots = List.copyOf(slots);
	}


	/** @return	Whether the record is about a household: some slot says how its people are related to the head (a census). */
	public boolean isHousehold(){
		return slots.stream()
			.anyMatch(Slot::relation);
	}

	/** @return	Whether the slot has the role that makes the person the subject of the event. */
	public static boolean isPrincipal(final Slot slot){
		return StringUtils.isBlank(slot.role()) || "principal".equalsIgnoreCase(slot.role());
	}

}
