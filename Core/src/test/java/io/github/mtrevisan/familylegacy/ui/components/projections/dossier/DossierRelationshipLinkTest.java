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
package io.github.mtrevisan.familylegacy.ui.components.projections.dossier;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NameReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;


/** The name of a relative in the relationships of the dossier is a link that shows the relative in the views. */
class DossierRelationshipLinkTest{

	private static FLEFRecord person(final String id, final String given){
		return FLEFRecord.createMainRecord(id, IndividualReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(IndividualReader.TAG_NAME)
				.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART)
					.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_TYPE, NameReader.ENUM_PART_TYPE_GIVEN))
					.addChild(FLEFRecord.createChildWithTagAndValue("value", given))));
	}

	private static FLEFRecord child(final String id, final String child, final String parent){
		return FLEFRecord.createMainRecord(id, RelationshipReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(RelationshipReader.TAG_SUBJECT)
				.addChild(FLEFRecord.createChildWithTagAndValue(RelationshipReader.TAG_INDIVIDUAL, child)))
			.addChild(FLEFRecord.createChildWithTag(RelationshipReader.TAG_TARGET)
				.addChild(FLEFRecord.createChildWithTagAndValue(RelationshipReader.TAG_INDIVIDUAL, parent)))
			.addChild(FLEFRecord.createChildWithTagAndValue(RelationshipReader.TAG_TYPE, RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD));
	}

	private static void collect(final Component component, final List<JLabel> labels){
		if(component instanceof JLabel label)
			labels.add(label);
		if(component instanceof Container container)
			for(final Component child : container.getComponents())
				collect(child, labels);
	}

	private static JLabel labelWith(final IndividualDossierPanel panel, final String text){
		final List<JLabel> labels = new ArrayList<>();
		collect(panel, labels);
		return labels.stream()
			.filter(label -> label.getText() != null && label.getText().contains(text))
			.findFirst()
			.orElseThrow(() -> new AssertionError("no label with " + text));
	}


	@Test
	void clickingTheNameOfARelativeShowsHim() throws Exception{
		final FLEFModel model = new FLEFModel();
		model.addRecord(person("I1", "Carla"));
		model.addRecord(person("I2", "Antonio"));
		model.addRecord(person("I3", "Bruno"));
		model.addRecord(child("R1", "I1", "I2"));
		model.addRecord(child("R2", "I3", "I2"));

		final List<String> shown = new ArrayList<>();
		SwingUtilities.invokeAndWait(() -> {
			final IndividualDossierPanel panel = new IndividualDossierPanel(model);
			panel.setOnNavigate(shown::add);
			panel.setIndividual("I1");

			//the parent and the sibling are links, the one with a record and the one without
			for(final String name : new String[]{"Antonio", "Bruno"}){
				final JLabel label = labelWith(panel, name);
				Assertions.assertEquals(java.awt.Cursor.HAND_CURSOR, label.getCursor().getType());
				label.dispatchEvent(new MouseEvent(label, MouseEvent.MOUSE_CLICKED, 0, 0, 1, 1, 1, false, MouseEvent.BUTTON1));
			}
		});

		Assertions.assertEquals(List.of("I2", "I3"), shown);
	}

}
