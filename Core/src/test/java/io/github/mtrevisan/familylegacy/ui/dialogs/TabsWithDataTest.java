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
package io.github.mtrevisan.familylegacy.ui.dialogs;

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.ui.handlers.HandlerRegistry;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;


/** The tab of the properties of a record that is in the file holds data, and its title is in bold, in every editor. */
class TabsWithDataTest{

	private static JTabbedPane tabsOf(final Component component){
		if(component instanceof JTabbedPane tabs)
			return tabs;
		if(component instanceof Container container)
			for(final Component child : container.getComponents()){
				final JTabbedPane tabs = tabsOf(child);
				if(tabs != null)
					return tabs;
			}
		return null;
	}

	@Test
	void thePropertiesOfARecordInTheFileAreInBoldInEveryEditor() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final String content;
		try(final InputStream stream = getClass().getResourceAsStream("/tests/TGMZ.flef")){
			content = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
		}
		final FLEFModel model = new FLEFParser().parse(content);
		final List<String> notBold = new ArrayList<>();
		int checked = 0;
		for(final String type : DialogsEscapeTest.recordTypes()){
			final List<FLEFRecord> records = model.getRecordsByType(type);
			if(records.isEmpty())
				continue;

			final FLEFRecord record = records.getFirst();
			final String[] title = new String[1];
			SwingUtilities.invokeAndWait(() -> {
				final BaseRecordDialog dialog = (BaseRecordDialog)HandlerRegistry.getHandler(type)
					.createEditDialog(null, model, record)
					.window();
				final JTabbedPane tabs = tabsOf(dialog.getContentPane());
				title[0] = tabs.getTitleAt(0);
				dialog.dispose();
			});
			checked ++;
			if(!title[0].startsWith("<html><b>"))
				notBold.add(type + " " + record.getId() + ": " + title[0]);
		}

		Assertions.assertTrue(checked > 10, "the file has records of too few types: " + checked);
		Assertions.assertTrue(notBold.isEmpty(), "editors whose properties tab is not in bold: " + notBold);
	}

}
