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
package io.github.mtrevisan.familylegacy.ui.tools.statistics;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.quality.Statistics;
import io.github.mtrevisan.familylegacy.quality.StatisticsCalculator;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContext;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolOperation;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import io.github.mtrevisan.familylegacy.ui.helpers.ProgressDialog;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.JOptionPane;
import javax.swing.SwingWorker;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;


/**
 * Opens the statistics dialog. The computation runs in a background
 * worker and reports progress through a {@link ProgressDialog}, so the
 * EDT stays free and the user sees what is happening.
 * <p>
 * The result dialog receives the fully computed {@link Statistics}
 * object, so it can be opened, closed, and reopened without recomputing.
 */
public final class StatisticsTool implements ToolOperation{

	private static final Logger LOGGER = LoggerFactory.getLogger(StatisticsTool.class);


	@Override
	public String getName(){
		return I18N.t("menu.tools.statistics");
	}

	@Override
	public void run(final ToolContext context){
		if(context == null)
			return;

		final FLEFModel model = context.model();
		if(model == null){
			MessageDialogs.show(context.owner(),
				I18N.t("message.no_model_loaded"), I18N.t("dialog.statistics.title"), JOptionPane.WARNING_MESSAGE);
			return;
		}

		//the copy is taken here, on the event dispatch thread: the computation must not read the model the user may be editing
		final FLEFModel reading = context.readOnlyModel();
		final ProgressDialog progress = new ProgressDialog(context.owner(),
			I18N.t("dialog.statistics.title"), I18N.t("progress.statistics.preparing"));

		final SwingWorker<Statistics, Void> worker = new SwingWorker<>(){
			@Override
			protected Statistics doInBackground(){
				return new StatisticsCalculator(reading)
					.compute((percent, message) -> {
						//the computation stops at its next progress step once the user has abandoned it
						if(isCancelled())
							throw new CancellationException();
						progress.update(percent, message);
					});
			}

			@Override
			protected void done(){
				progress.close();
				//the user abandoned the operation (ESC): its result is thrown away
				if(isCancelled())
					return;
				try{
					final Statistics stats = get();
					new StatisticsDialog(context.owner(), stats, model)
						.setVisible(true);
				}
				catch(final InterruptedException ex){
					Thread.currentThread().interrupt();
				}
				catch(final ExecutionException ex){
					LOGGER.error("Statistics computation failed", ex);
					final Throwable cause = (ex.getCause() != null? ex.getCause(): ex);
					MessageDialogs.show(context.owner(),
						I18N.l("dialog.statistics.error") + StringUtils.LF + cause.getMessage(), I18N.t("dialog.statistics.title"), JOptionPane.ERROR_MESSAGE);
				}
			}
		};

		progress.onCancel(() -> worker.cancel(true));
		worker.execute();
		progress.setVisible(true);
	}

	@Override
	public boolean isEnabled(final ToolContext context){
		return (context != null && context.hasAnyRecords());
	}

}
