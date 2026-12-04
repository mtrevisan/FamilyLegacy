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
package io.github.mtrevisan.familylegacy.ui.tools.places;

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.temporal.PlaceHistory;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.lang.reflect.InvocationTargetException;


/** The place history window: the three lists say what the data say, the filters and the inclusion of the places inside work. */
class PlaceHistoryDialogTest{

	private static final String FLEF = """
		header {
			protocol {
				name Family LEgacy Format
				version 0.2.0
			}
			date 2026-01-01T00:00:00Z
		}
		place P1 {
			name.value Sacile
			type city
			audit.creation.date 2020-01-01T00:00:00Z
		}
		place P2 {
			name.value Treviso
			type province
			audit.creation.date 2020-01-01T00:00:00Z
		}
		place P3 {
			name.value Pordenone
			type province
			audit.creation.date 2020-01-01T00:00:00Z
		}
		place P4 {
			name.value Cavolano
			type hamlet
			audit.creation.date 2020-01-01T00:00:00Z
		}
		place_relationship PR1 {
			subject.place P1
			target.place P2
			type administrative_part_of
			valid_to.value.point.value.full_date 1866-12-31
			audit.creation.date 2020-01-01T00:00:00Z
		}
		place_relationship PR2 {
			subject.place P1
			target.place P3
			type administrative_part_of
			valid_from.value.point.value.full_date 1867-01-01
			audit.creation.date 2020-01-01T00:00:00Z
		}
		place_relationship PR3 {
			subject.place P4
			target.place P1
			type administrative_part_of
			audit.creation.date 2020-01-01T00:00:00Z
		}
		individual I1 {
			name {
				part {
					type given
					value Mario
				}
			}
		}
		event E1 {
			type birth
			date.value.point.value.full_date 1850-05-01
			place.place P1
		}
		event_participation EP1 {
			event E1
			participant.individual I1
			role principal
		}
		event E2 {
			type baptism
			date.value.point.value.full_date 1850-05-10
			place.place P4
		}
		event_participation EP2 {
			event E2
			participant.individual I1
			role principal
		}
		""";


	private static void onEdt(final Runnable action) throws InterruptedException, InvocationTargetException{
		SwingUtilities.invokeAndWait(action);
	}

	@Test
	void theListsShowTheHistoryOfThePlaceAndFollowTheInclusionOfThePlacesInside() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless());

		final FLEFModel model = new FLEFParser().parse(FLEF);
		onEdt(() -> {
			final PlaceHistoryDialog dialog = new PlaceHistoryDialog(null, model, "P1");
			Assertions.assertEquals("P1", dialog.result().place().getId());
			//the places inside are included at the start: the birth, the baptism, the two jurisdictions the place has and the one of the
			//hamlet that points to it
			Assertions.assertEquals(5, dialog.chronologyTable().getRowCount());
			Assertions.assertEquals(1, dialog.residentsTable().getRowCount());
			//a fact for the birth and one for the baptism
			Assertions.assertEquals(2, dialog.residentsTable().getModel().getValueAt(0, 3));

			//the eras of the only kind there is
			Assertions.assertEquals(1, dialog.erasKind().getItemCount());
			Assertions.assertEquals(2, dialog.erasTable().getRowCount());
			Assertions.assertTrue(dialog.erasTable().getModel().getValueAt(0, 2).toString().contains("Treviso"));
			Assertions.assertTrue(dialog.erasTable().getModel().getValueAt(1, 2).toString().contains("Pordenone"));

			//without the places inside the baptism goes away
			final int withInside = dialog.chronologyTable().getRowCount();
			dialog.insideBox().doClick();
			Assertions.assertEquals(withInside - 1, dialog.chronologyTable().getRowCount());

			//the jurisdictions can be filtered out
			final int all = dialog.chronologyTable().getRowCount();
			dialog.kindBox(PlaceHistory.Kind.JURISDICTION).doClick();
			Assertions.assertTrue(dialog.chronologyTable().getRowCount() < all);
			dialog.dispose();
		});
	}

	@Test
	void anUnknownPlaceGivesTheHintAndEmptyLists() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless());

		final FLEFModel model = new FLEFParser().parse(FLEF);
		onEdt(() -> {
			final PlaceHistoryDialog dialog = new PlaceHistoryDialog(null, model, "x");
			Assertions.assertTrue(dialog.result().isEmpty());
			Assertions.assertEquals(0, dialog.chronologyTable().getRowCount());
			Assertions.assertEquals(0, dialog.residentsTable().getRowCount());
			Assertions.assertEquals(0, dialog.erasTable().getRowCount());
			Assertions.assertFalse(dialog.summaryLabelText().isBlank());
			dialog.dispose();
		});
	}

}
