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
package io.github.mtrevisan.familylegacy.ui.components;

import io.github.mtrevisan.familylegacy.io.model.readers.PrivacyReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;


/** The privacy panel: the level is required when a reason or an expiration date is given; a public level has no reason. */
class PrivacyPanelTest{

	@Test
	void aReasonOrAnExpirationWithoutLevelIsRefused(){
		Assertions.assertTrue(PrivacyPanel.lacksLevel(null, "copyright", null));
		Assertions.assertTrue(PrivacyPanel.lacksLevel("", null, "2030-12-31T23:59:59Z"));
		Assertions.assertFalse(PrivacyPanel.lacksLevel(null, null, null));
		Assertions.assertFalse(PrivacyPanel.lacksLevel(" ", " ", ""));
		Assertions.assertFalse(PrivacyPanel.lacksLevel("restricted", "copyright", "2030-12-31T23:59:59Z"));
	}

	@Test
	void aPublicLevelDropsTheReason() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The panels need a display");

		final FLEFRecord[] saved = new FLEFRecord[1];
		SwingUtilities.invokeAndWait(() -> {
			final PrivacyPanel panel = new PrivacyPanel(PrivacyReader.TAG_PRIVACY);
			final FLEFRecord record = FLEFRecord.createChildWithTag(PrivacyReader.TAG_PRIVACY)
				.addChild(FLEFRecord.createChildWithTagAndValue(PrivacyReader.TAG_LEVEL, PrivacyReader.ENUM_LEVEL_PUBLIC))
				.addChild(FLEFRecord.createChildWithTagAndValue(PrivacyReader.TAG_REASON, "copyright"));
			panel.load(record);
			Assertions.assertTrue(panel.validateData());
			final FLEFRecord target = FLEFRecord.createChildWithTag(PrivacyReader.TAG_PRIVACY);
			panel.save(target);
			saved[0] = target;
		});

		Assertions.assertNull(FLEFRecordHelper.getChildValue(saved[0], PrivacyReader.TAG_REASON));
	}

}
