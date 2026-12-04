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
package io.github.mtrevisan.familylegacy.ui.components.dates;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;


/**
 * Basis, cultural norms and margin are shown only when the date is approximate.
 */
class ApproximatePanelTest{

	@Test
	void theDetailsAreHiddenUntilTheDateIsApproximate() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The panel needs a display");

		SwingUtilities.invokeAndWait(() -> {
			final ApproximatePanel panel = new ApproximatePanel(DateReader.TAG_APPROXIMATE, null, new FLEFModel());
			Assertions.assertFalse(panel.isDetailsVisible());

			panel.set("calculated", "P2Y");
			Assertions.assertTrue(panel.isDetailsVisible());
			Assertions.assertTrue(panel.hasData());

			panel.clear();
			Assertions.assertFalse(panel.isDetailsVisible());
			Assertions.assertFalse(panel.hasData());
		});
	}

	@Test
	void aDateThatIsAlreadyApproximateOpensWithTheDetails() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The panel needs a display");

		SwingUtilities.invokeAndWait(() -> {
			final ApproximatePanel source = new ApproximatePanel(DateReader.TAG_APPROXIMATE, null, new FLEFModel());
			source.set("stated", "P1Y");
			final FLEFRecord record = FLEFRecord.createEmpty();
			source.saveToRecord(record);

			final ApproximatePanel panel = new ApproximatePanel(DateReader.TAG_APPROXIMATE, null, new FLEFModel());
			panel.loadFromRecord(record);

			Assertions.assertTrue(panel.isDetailsVisible());
		});
	}

	@Test
	void theBasisIsOptionalAndTheCulturalNormsBelongToTheConventionalBasisOnly() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The panel needs a display");

		SwingUtilities.invokeAndWait(() -> {
			final ApproximatePanel panel = new ApproximatePanel(DateReader.TAG_APPROXIMATE, null, new FLEFModel());

			//approximate with no basis is valid
			panel.set(null, null);
			Assertions.assertTrue(panel.validateData());
			Assertions.assertFalse(panel.isCulturalNormsVisible());

			panel.set("stated", null);
			Assertions.assertFalse(panel.isCulturalNormsVisible());

			//a conventional basis needs a cultural norm
			panel.set("conventional", null);
			Assertions.assertTrue(panel.isCulturalNormsVisible());
		});
	}

}
