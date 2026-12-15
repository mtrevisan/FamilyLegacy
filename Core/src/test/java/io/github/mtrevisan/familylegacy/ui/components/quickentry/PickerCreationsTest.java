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
package io.github.mtrevisan.familylegacy.ui.components.quickentry;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceReader;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceRelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;


/** What a picker makes while a dialog is open is not left in the file if the dialog does not use it. */
class PickerCreationsTest{

	private FLEFModel model;
	private PickerCreations creations;


	@BeforeEach
	void setUp(){
		model = new FLEFModel();
		creations = new PickerCreations(model);
		model.addRecord(FLEFRecord.createMainRecord("P0", PlaceReader.TYPE));
	}


	private void make(final String... ids){
		for(final String id : ids)
			model.addRecord(FLEFRecord.createMainRecord(id, PlaceReader.TYPE));
	}


	@Test
	void aRecordMadeAndNotUsedIsTakenAway(){
		creations.watch(() -> make("P1"));

		Assertions.assertNotNull(model.getRecordById("P1"));
		creations.discardExcept(List.of());

		Assertions.assertNull(model.getRecordById("P1"));
		//what was there before is not touched
		Assertions.assertNotNull(model.getRecordById("P0"));
	}

	@Test
	void aRecordThatTheDialogUsesStays(){
		creations.watch(() -> make("P1", "P2"));
		creations.discardExcept(List.of("P1"));

		Assertions.assertNotNull(model.getRecordById("P1"));
		Assertions.assertNull(model.getRecordById("P2"));
	}

	@Test
	void aRecordThatAnotherOneRefersToStays(){
		creations.watch(() -> make("P1"));
		//the dialog made an event in a place that the picker made
		model.addRecord(FLEFRecord.createMainRecord("E1", EventReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(EventReader.TAG_PLACE, "P1")));
		creations.discardExcept(List.of());

		Assertions.assertNotNull(model.getRecordById("P1"));
	}

	@Test
	void whatAKeptRecordIsMadeWithStaysWithIt(){
		//a place made with the place that contains it
		creations.watch(() -> {
			make("P1", "P2", "P3");
			model.addRecord(FLEFRecord.createMainRecord("R1", PlaceRelationshipReader.TYPE)
				.addChild(FLEFRecord.createChildWithTagAndValue(PlaceRelationshipReader.TAG_TARGET, "P2")));
		});
		model.addRecord(FLEFRecord.createMainRecord("E1", EventReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(EventReader.TAG_PLACE, "R1")));
		creations.discardExcept(List.of());

		Assertions.assertNotNull(model.getRecordById("R1"));
		Assertions.assertNotNull(model.getRecordById("P2"));
		Assertions.assertNull(model.getRecordById("P1"));
		Assertions.assertNull(model.getRecordById("P3"));
	}

	@Test
	void nothingMadeMeansNothingTakenAway(){
		creations.watch(() -> {});
		creations.discardExcept(List.of());

		Assertions.assertEquals(1, model.getRecordCount());
		Assertions.assertFalse(creations.hasCreated());
	}

}
