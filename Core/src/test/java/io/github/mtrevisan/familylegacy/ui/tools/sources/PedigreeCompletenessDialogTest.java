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
package io.github.mtrevisan.familylegacy.ui.tools.sources;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EvidenceQualifiersReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualAttributeReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.NameReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.reports.PedigreeCompleteness;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;


/** The pedigree completeness window: the matrix and the list say the same, a click on one selects the other, and it is drawn. */
class PedigreeCompletenessDialogTest{

	private static FLEFRecord person(final String id, final String given){
		return FLEFRecord.createMainRecord(id, IndividualReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(IndividualReader.TAG_NAME)
				.addChild(FLEFRecord.createChildWithTag(NameReader.TAG_PART)
					.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_TYPE, "given"))
					.addChild(FLEFRecord.createChildWithTagAndValue(NameReader.TAG_VALUE, given))));
	}

	private static FLEFRecord citation(final boolean good){
		final FLEFRecord citation = FLEFRecord.createChildWithTag(SourceCitationReader.TAG_SOURCE)
			.addChild(FLEFRecord.createChildWithTagAndValue(SourceCitationReader.TAG_SOURCE, "S1"));
		if(good)
			citation.addChild(FLEFRecord.createChildWithTag(SourceCitationReader.TAG_EVIDENCE)
				.addChild(FLEFRecord.createChildWithTagAndValue(EvidenceQualifiersReader.TAG_SOURCE_TYPE,
					EvidenceQualifiersReader.ENUM_SOURCE_TYPE_ORIGINAL))
				.addChild(FLEFRecord.createChildWithTagAndValue(EvidenceQualifiersReader.TAG_INFORMATION_TYPE,
					EvidenceQualifiersReader.INFORMATION_TYPE_PRIMARY)));
		return citation;
	}

	private static FLEFRecord childOf(final String id, final String child, final String parent){
		return FLEFRecord.createMainRecord(id, RelationshipReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(RelationshipReader.TAG_SUBJECT)
				.addChild(FLEFRecord.createChildWithTagAndValue(RelationshipReader.TAG_INDIVIDUAL, child)))
			.addChild(FLEFRecord.createChildWithTag(RelationshipReader.TAG_TARGET)
				.addChild(FLEFRecord.createChildWithTagAndValue(RelationshipReader.TAG_INDIVIDUAL, parent)))
			.addChild(FLEFRecord.createChildWithTagAndValue(RelationshipReader.TAG_TYPE, RelationshipReader.ENUM_TYPE_BIOLOGICAL_CHILD));
	}

	private static FLEFRecord sex(final String id, final String individual, final String value){
		return FLEFRecord.createMainRecord(id, IndividualAttributeReader.TYPE)
			.addChild(FLEFRecord.createChildWithTagAndValue(IndividualAttributeReader.TAG_INDIVIDUAL, individual))
			.addChild(FLEFRecord.createChildWithTagAndValue(IndividualAttributeReader.TAG_TYPE, IndividualAttributeReader.ENUM_TYPE_SEX))
			.addChild(FLEFRecord.createChildWithTagAndValue(IndividualAttributeReader.TAG_VALUE, value));
	}

	/** R is well proven, F only cited, M not cited at all; the parents of F and of M are not in the file. */
	private static FLEFModel small(){
		final FLEFModel model = new FLEFModel();
		model.addRecord(person("R", "Rosa"));
		model.addRecord(person("F", "Fabio"));
		model.addRecord(person("M", "Maria"));
		model.getRecordById("R").addChild(citation(true));
		model.getRecordById("F").addChild(citation(false));
		model.addRecord(sex("A1", "F", "male"));
		model.addRecord(sex("A2", "M", "female"));
		model.addRecord(childOf("C1", "R", "F"));
		model.addRecord(childOf("C2", "R", "M"));
		return model;
	}

	/**
	 * Four generations of ancestors of R with every person from the first three generations known, and a fourth that is known only on
	 * some branches; how well each person is proven goes by the position. The father of a person is 2n, the mother 2n + 1.
	 */
	private static FLEFModel big(){
		final FLEFModel model = new FLEFModel();
		model.addRecord(person("P1", "Rosa"));
		int relationships = 0;
		for(int number = 2; number < 32; number ++){
			//of the great-great-grandparents only the ones of the father of the father are known; the father of the mother (6) is the
			//father of the father (4): the person is met again, with the parents
			if(number > 19 || number == 6 || number == 12 || number == 13)
				continue;

			final String id = "P" + number;
			model.addRecord(person(id, "Person " + number));
			model.addRecord(sex("X" + number, id, number % 2 == 0? "male": "female"));
			model.addRecord(childOf("C" + (relationships ++), "P" + number / 2, id));
			switch(number % 4){
				case 0 -> model.getRecordById(id).addChild(citation(true));
				case 1 -> model.getRecordById(id).addChild(citation(false));
				default -> {
				}
			}
		}
		model.addRecord(childOf("CC", "P3", "P4"));
		return model;
	}

	private static void tables(final Container container, final List<JTable> found){
		for(final Component child : container.getComponents()){
			if(child instanceof JTable table)
				found.add(table);
			if(child instanceof Container nested)
				tables(nested, found);
		}
	}

	private static MouseEvent click(final PedigreeMatrixPanel matrix, final Point at, final int count){
		return new MouseEvent(matrix, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0, at.x, at.y, count, false,
			MouseEvent.BUTTON1);
	}


	@Test
	void theListHasWhatToLookForAndAClickOnTheMatrixSelectsItsRow() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");

		final int[] rows = new int[1];
		final int[] first = new int[1];
		final int[] selectedRow = new int[1];
		final int[] selectedCell = new int[1];
		final String[] summary = new String[1];
		SwingUtilities.invokeAndWait(() -> {
			final PedigreeCompletenessDialog dialog = new PedigreeCompletenessDialog(null, small(), "R");
			final List<JTable> tables = new ArrayList<>();
			tables(dialog, tables);
			final JTable work = dialog.workTable();
			final PedigreeMatrixPanel matrix = dialog.matrix();
			matrix.setSize(900, 480);

			//M is not cited (position 3); the parents of F (4, 5) and of M (6, 7) are missing; nothing is expected beyond them
			rows[0] = work.getRowCount();
			first[0] = (Integer)work.getValueAt(0, 0);
			summary[0] = dialog.summaryLabelText();

			final Rectangle cell = matrix.bounds(6);
			final Point center = new Point(cell.x + cell.width / 2, cell.y + cell.height / 2);
			for(final MouseListener listener : matrix.getMouseListeners())
				listener.mouseClicked(click(matrix, center, 1));
			selectedRow[0] = (Integer)work.getValueAt(work.getSelectedRow(), 0);
			selectedCell[0] = matrix.selectedNumber();
			dialog.dispose();
		});

		Assertions.assertEquals(5, rows[0]);
		Assertions.assertEquals(3, first[0]);
		Assertions.assertEquals(6, selectedRow[0]);
		Assertions.assertEquals(6, selectedCell[0]);
		//the individual is not counted among the ancestors: 2 of the 62 positions of the five generations are known
		Assertions.assertTrue(summary[0].startsWith("2 of 62 "), summary[0]);
	}

	@Test
	void aRowOfTheListSelectsItsCellOnTheMatrix() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");

		final int[] selectedCell = new int[1];
		SwingUtilities.invokeAndWait(() -> {
			final PedigreeCompletenessDialog dialog = new PedigreeCompletenessDialog(null, small(), "R");
			final JTable work = dialog.workTable();
			work.setRowSelectionInterval(2, 2);
			selectedCell[0] = dialog.matrix().selectedNumber();
			dialog.dispose();
		});

		//the rows are 3, 4, 5, 6, 7
		Assertions.assertEquals(5, selectedCell[0]);
	}

	@Test
	void theMatrixHasTheParentsAboveTheirParentsAndNothingWhereNothingIsExpected() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");

		final Rectangle[] boxes = new Rectangle[5];
		final int[] at = new int[2];
		SwingUtilities.invokeAndWait(() -> {
			final PedigreeCompletenessDialog dialog = new PedigreeCompletenessDialog(null, small(), "R");
			final PedigreeMatrixPanel matrix = dialog.matrix();
			matrix.setSize(900, 480);

			boxes[0] = matrix.bounds(1);
			boxes[1] = matrix.bounds(2);
			boxes[2] = matrix.bounds(3);
			boxes[3] = matrix.bounds(4);
			boxes[4] = matrix.bounds(5);
			//the position 8 is not expected (the child, 4, is missing): clicking on it finds nothing
			final Rectangle none = matrix.bounds(8);
			at[0] = matrix.numberAt(none.x + none.width / 2, none.y + none.height / 2);
			at[1] = matrix.numberAt(0, 0);
			dialog.dispose();
		});

		//the individual spans the whole width, the father is on the left of the mother and above his own parents
		Assertions.assertTrue(boxes[1].x < boxes[2].x);
		Assertions.assertEquals(boxes[3].x, boxes[1].x);
		Assertions.assertTrue(boxes[3].x + boxes[3].width <= boxes[4].x);
		Assertions.assertTrue(boxes[1].y > boxes[0].y);
		Assertions.assertTrue(boxes[3].y > boxes[1].y);
		Assertions.assertEquals(0, at[0]);
		Assertions.assertEquals(0, at[1]);
	}

	@Test
	void withoutAnIndividualTheWindowAsksForOne() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");

		final int[] rows = new int[1];
		final PedigreeCompleteness[] pedigree = new PedigreeCompleteness[1];
		SwingUtilities.invokeAndWait(() -> {
			final PedigreeCompletenessDialog dialog = new PedigreeCompletenessDialog(null, small(), null);
			rows[0] = dialog.workTable().getRowCount();
			pedigree[0] = dialog.pedigree();
			dialog.dispose();
		});

		Assertions.assertEquals(0, rows[0]);
		Assertions.assertNull(pedigree[0]);
	}

	@Test
	void everyLevelHasASignAndAColourExceptWhatIsNotExpected(){
		for(final PedigreeCompleteness.Level level : PedigreeCompleteness.Level.values()){
			if(level == PedigreeCompleteness.Level.NONE){
				Assertions.assertTrue(PedigreeMatrixPanel.sign(level).isEmpty());
				Assertions.assertNull(PedigreeMatrixPanel.fill(level));
			}
			else{
				Assertions.assertFalse(PedigreeMatrixPanel.sign(level).isEmpty(), level.name());
				Assertions.assertNotNull(PedigreeMatrixPanel.fill(level), level.name());
			}
		}
	}

	/** Draws the matrix of a bigger tree into a PNG, to look at it: only if the environment variable {@code GROUP_VIEW_IMAGES} names a folder. */
	@Test
	void theMatrixIsDrawn() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");

		final String folder = System.getenv("GROUP_VIEW_IMAGES");
		final BufferedImage[] images = new BufferedImage[3];
		SwingUtilities.invokeAndWait(() -> {
			final PedigreeCompletenessDialog dialog = new PedigreeCompletenessDialog(null, big(), "P1");
			final PedigreeMatrixPanel matrix = dialog.matrix();
			matrix.setSize(1000, matrix.getPreferredSize().height);
			matrix.select(5);
			images[0] = paint(matrix);
			//a narrow window: the cells are narrow, the names go upwards
			matrix.setSize(560, matrix.getPreferredSize().height);
			images[1] = paint(matrix);
			dialog.dispose();
		});

		//the whole window, shown in a frame (a modal dialog would block): the content is laid out only once the window is displayed
		final JFrame[] frame = new JFrame[1];
		final PedigreeCompletenessDialog[] dialog = new PedigreeCompletenessDialog[1];
		SwingUtilities.invokeAndWait(() -> {
			dialog[0] = new PedigreeCompletenessDialog(null, big(), "P1");
			frame[0] = new JFrame();
			frame[0].setContentPane((JComponent)dialog[0].getContentPane());
			frame[0].setSize(1040, 760);
			frame[0].setVisible(true);
		});
		for(int i = 0; i < 4; i ++)
			SwingUtilities.invokeAndWait(() -> {});
		SwingUtilities.invokeAndWait(() -> {
			final BufferedImage image = new BufferedImage(frame[0].getWidth(), frame[0].getHeight(), BufferedImage.TYPE_INT_RGB);
			final Graphics2D g = image.createGraphics();
			frame[0].paint(g);
			g.dispose();
			images[2] = image;
			frame[0].dispose();
		});

		Assertions.assertNotNull(images[0]);
		if(folder != null){
			ImageIO.write(images[0], "png", new File(folder, "pedigree-completeness.png"));
			ImageIO.write(images[1], "png", new File(folder, "pedigree-completeness-narrow.png"));
			ImageIO.write(images[2], "png", new File(folder, "pedigree-completeness-window.png"));
		}
	}

	private static BufferedImage paint(final PedigreeMatrixPanel matrix){
		final BufferedImage image = new BufferedImage(matrix.getWidth(), matrix.getHeight(), BufferedImage.TYPE_INT_RGB);
		final Graphics2D g = image.createGraphics();
		try{
			matrix.paint(g);
		}
		finally{
			g.dispose();
		}
		return image;
	}

}
