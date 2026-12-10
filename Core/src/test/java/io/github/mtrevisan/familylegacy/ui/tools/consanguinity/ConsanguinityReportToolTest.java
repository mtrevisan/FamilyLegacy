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
package io.github.mtrevisan.familylegacy.ui.tools.consanguinity;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContext;
import io.github.mtrevisan.familylegacy.ui.helpers.ProgressDialog;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;


/** The tool of the consanguinity report shows the report once it is computed, and nothing else is left over it. */
class ConsanguinityReportToolTest{

	@Test
	void theReportIsShownWhenItIsComputed() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "needs a display");
		final FLEFModel model = CousinMarriage.model();
		final JPanel panel = new JPanel();
		final JFrame frame = new JFrame("main");
		frame.add(panel);
		frame.setSize(600, 400);
		frame.setVisible(true);
		final ToolContext context = new ToolContext(model, "I1", panel, null);

		final List<String> texts = new ArrayList<>();
		final List<Boolean> progressAlongTheReport = new ArrayList<>();
		final List<Throwable> errors = new ArrayList<>();
		Thread.setDefaultUncaughtExceptionHandler((t, e) -> errors.add(e));
		final Timer watcher = new Timer(20, e -> {
			boolean report = false;
			boolean progress = false;
			for(final Window window : Window.getWindows())
				if(window.isShowing()){
					if(window instanceof ConsanguinityReportDialog dialog){
						report = true;
						if(texts.isEmpty())
							texts.add(dialog.reportText());
					}
					else if(window instanceof ProgressDialog)
						progress = true;
				}
			if(report)
				progressAlongTheReport.add(progress);
		});
		watcher.start();
		SwingUtilities.invokeLater(() -> new ConsanguinityReportTool().run(context));
		try{
			for(int i = 0; i < 100 && texts.isEmpty(); i ++)
				Thread.sleep(50);
			Thread.sleep(300);
		}
		finally{
			watcher.stop();
			SwingUtilities.invokeAndWait(() -> {
				for(final Window window : Window.getWindows())
					if(window != frame)
						window.dispose();
			});
			frame.dispose();
		}

		Assertions.assertTrue(errors.isEmpty(), errors.toString());
		Assertions.assertEquals(1, texts.size(), "the report was not shown");
		Assertions.assertTrue(texts.get(0).contains("Xavier"), texts.get(0));
		//the window that said that the report was being computed is not there any more when the report is
		Assertions.assertFalse(progressAlongTheReport.contains(true), progressAlongTheReport.toString());
	}

}
