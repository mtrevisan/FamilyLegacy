/**
 * Copyright (c) 2020-2022 Mauro Trevisan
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
package io.github.mtrevisan.familylegacy.ui.components.projections;

import io.github.mtrevisan.familylegacy.individual.IndividualSummary;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.GroupReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NameReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.preferences.BoxAppearance;
import io.github.mtrevisan.familylegacy.ui.components.projections.common.BoxPanelType;
import io.github.mtrevisan.familylegacy.ui.components.projections.group.GroupData;
import io.github.mtrevisan.familylegacy.ui.components.projections.group.GroupPanel;
import io.github.mtrevisan.familylegacy.ui.components.projections.individual.IndividualPanel;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.GridLayout;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;


/** What a box shows follows the choice of the user: the content, the photo, the age and the occupation. */
class BoxAppearancePanelsTest{

	private static FLEFModel model(){
		final FLEFModel model = new FLEFModel();
		model.addRecord(FLEFRecord.createMainRecord("I1", IndividualReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(IndividualReader.TAG_NAME)
				.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART)
					.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_TYPE, NameReader.ENUM_PART_TYPE_GIVEN))
					.addChild(FLEFRecord.createChildWithTagAndValue("value", "Giovanni")))
				.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART)
					.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_TYPE, NameReader.ENUM_PART_TYPE_FAMILY))
					.addChild(FLEFRecord.createChildWithTagAndValue("value", "Masutti"))))
);
		model.addRecord(occupation("A1", "Farmer"));
		model.addRecord(occupation("A2", "Miller"));
		model.addRecord(FLEFRecord.createMainRecord("G1", GroupReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(GroupReader.TAG_NAME)
				.addChild(FLEFRecord.createChildWithTagAndValue("value", "Masutti family")))
			.addChild(FLEFRecord.createChildWithTagAndValue(GroupReader.TAG_TYPE, GroupReader.ENUM_TYPE_FAMILY)));
		return model;
	}

	private static FLEFRecord occupation(final String id, final String value){
		return FLEFRecord.createMainRecord(id, IndividualAttributeReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(IndividualReader.TYPE.toLowerCase(Locale.ROOT), "I1"))
			.addChild(FLEFRecord.createChildWithTagAndValue(IndividualAttributeReader.TAG_TYPE, IndividualAttributeReader.ENUM_TYPE_OCCUPATION))
			.addChild(FLEFRecord.createChildWithTagAndValue(IndividualAttributeReader.TAG_VALUE, value));
	}

	private static IndividualPanel individual(final FLEFModel model, final BoxPanelType type, final BoxAppearance appearance){
		return individual(model, "I1", type, appearance);
	}

	private static IndividualPanel individual(final FLEFModel model, final String id, final BoxPanelType type, final BoxAppearance appearance){
		return IndividualPanel.create(type, model)
			.withAppearance(appearance)
			.withIndividualData(IndividualSummary.create(model.getRecordById(id), Map.of(), model));
	}

	/** An individual whose name is written from right to left, and so are its occupations. */
	private static void addRightToLeft(final FLEFModel model){
		model.addRecord(FLEFRecord.createMainRecord("I2", IndividualReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(IndividualReader.TAG_NAME)
				.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART)
					.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_TYPE, NameReader.ENUM_PART_TYPE_GIVEN))
					.addChild(FLEFRecord.createChildWithTagAndValue("value", "\u0645\u062d\u0645\u062f")))
				.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART)
					.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_TYPE, NameReader.ENUM_PART_TYPE_FAMILY))
					.addChild(FLEFRecord.createChildWithTagAndValue("value", "\u0627\u0644\u0641\u0627\u0631\u0633")))));
		model.addRecord(FLEFRecord.createMainRecord("A9", IndividualAttributeReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(IndividualReader.TYPE.toLowerCase(Locale.ROOT), "I2"))
			.addChild(FLEFRecord.createChildWithTagAndValue(IndividualAttributeReader.TAG_TYPE, IndividualAttributeReader.ENUM_TYPE_OCCUPATION))
			.addChild(FLEFRecord.createChildWithTagAndValue(IndividualAttributeReader.TAG_VALUE, "\u05d7\u05e7\u05dc\u05d0\u05d9 \u0645\u0632\u0627\u0631\u0639")));
	}

	private static GroupPanel group(final FLEFModel model, final BoxPanelType type, final BoxAppearance appearance){
		return GroupPanel.create(type, model)
			.withAppearance(appearance)
			.withGroupData(GroupData.create(model.getRecordById("G1"), model));
	}

	/** @return	The text of the labels that are visible. */
	private static List<String> visibleTexts(final Container container){
		final List<String> texts = new ArrayList<>();
		for(final Component child : container.getComponents()){
			if(!child.isVisible())
				continue;

			if(child instanceof JLabel label && label.getText() != null && !label.getText().isEmpty())
				texts.add(label.getText());
			else if(child instanceof Container nested)
				texts.addAll(visibleTexts(nested));
		}
		return texts;
	}

	/** @return	Whether a label with the icon of the photo is visible. */
	private static boolean hasVisiblePhoto(final Container container){
		for(final Component child : container.getComponents()){
			if(!child.isVisible())
				continue;

			if(child instanceof JLabel label && label.getIcon() != null && (label.getText() == null || label.getText().isEmpty()))
				return true;
			if(child instanceof Container nested && hasVisiblePhoto(nested))
				return true;
		}
		return false;
	}


	@Test
	void theStandardContentHasTheYearsAndNotTheOccupation(){
		final FLEFModel model = model();

		final List<String> texts = visibleTexts(individual(model, BoxPanelType.PRIMARY, BoxAppearance.DEFAULT));

		Assertions.assertFalse(texts.contains("Farmer"), texts.toString());
		Assertions.assertTrue(texts.stream().anyMatch(text -> text.contains("\u2012")), texts.toString());
		Assertions.assertTrue(hasVisiblePhoto(individual(model, BoxPanelType.PRIMARY, BoxAppearance.DEFAULT)));
	}

	@Test
	void theDetailedContentHasTheOccupationInThePrimaryBoxOnly(){
		final FLEFModel model = model();
		final BoxAppearance detailed = new BoxAppearance(BoxAppearance.Density.DETAILED, true, false, false);

		final List<String> primary = visibleTexts(individual(model, BoxPanelType.PRIMARY, detailed));
		final List<String> secondary = visibleTexts(individual(model, BoxPanelType.SECONDARY, detailed));

		//two occupations: the first and how many others
		Assertions.assertTrue(primary.contains("Farmer +1"), primary.toString());
		//a secondary box has no room for it
		Assertions.assertTrue(secondary.stream().noneMatch(text -> text.contains("Farmer")), secondary.toString());
	}

	@Test
	void theCompactContentHasTheNameOnly(){
		final FLEFModel model = model();
		final BoxAppearance compact = new BoxAppearance(BoxAppearance.Density.COMPACT, true, true, true);

		final IndividualPanel individual = individual(model, BoxPanelType.PRIMARY, compact);
		final GroupPanel group = group(model, BoxPanelType.PRIMARY, compact);

		Assertions.assertTrue(visibleTexts(individual).isEmpty(), visibleTexts(individual).toString());
		//the type of the group goes with the years
		Assertions.assertTrue(visibleTexts(group).isEmpty(), visibleTexts(group).toString());
	}

	@Test
	void withoutThePhotoTheBoxHasNone(){
		final FLEFModel model = model();
		final BoxAppearance noPhoto = new BoxAppearance(BoxAppearance.Density.STANDARD, false, false, false);

		Assertions.assertFalse(hasVisiblePhoto(individual(model, BoxPanelType.PRIMARY, noPhoto)));
		Assertions.assertFalse(hasVisiblePhoto(group(model, BoxPanelType.SECONDARY, noPhoto)));
	}

	@Test
	void theBoxesCanBeSeen() throws Exception{
		final String dir = System.getenv("BOX_IMAGES");
		Assumptions.assumeTrue(dir != null && !GraphicsEnvironment.isHeadless());

		final FLEFModel model = model();
		addRightToLeft(model);
		final BoxAppearance[] choices = {
			new BoxAppearance(BoxAppearance.Density.COMPACT, false, false, false),
			BoxAppearance.DEFAULT,
			new BoxAppearance(BoxAppearance.Density.DETAILED, true, false, false)};
		final JFrame[] frame = new JFrame[1];
		final JPanel[] content = new JPanel[1];
		SwingUtilities.invokeAndWait(() -> {
			content[0] = new JPanel(new GridLayout(0, 4, 8, 8));
			for(final BoxAppearance choice : choices){
				content[0].add(individual(model, BoxPanelType.PRIMARY, choice));
				content[0].add(individual(model, BoxPanelType.SECONDARY, choice));
				content[0].add(individual(model, "I2", BoxPanelType.PRIMARY, choice));
				content[0].add(individual(model, "I2", BoxPanelType.SECONDARY, choice));
			}
			frame[0] = new JFrame();
			frame[0].add(content[0]);
			frame[0].setSize(900, 700);
			frame[0].setVisible(true);
		});
		for(int i = 0; i < 4; i ++)
			SwingUtilities.invokeAndWait(() -> {});
		SwingUtilities.invokeAndWait(() -> {
			final BufferedImage image = new BufferedImage(content[0].getWidth(), content[0].getHeight(), BufferedImage.TYPE_INT_RGB);
			final Graphics2D g = image.createGraphics();
			g.setColor(java.awt.Color.WHITE);
			g.fillRect(0, 0, image.getWidth(), image.getHeight());
			content[0].paint(g);
			g.dispose();
			try{
				ImageIO.write(image, "png", new File(dir, "boxes.png"));
			}
			catch(final IOException e){
				throw new UncheckedIOException(e);
			}
			frame[0].dispose();
		});
	}

}
