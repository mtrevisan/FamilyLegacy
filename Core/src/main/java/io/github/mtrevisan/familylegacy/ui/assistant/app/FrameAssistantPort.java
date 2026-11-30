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
package io.github.mtrevisan.familylegacy.ui.assistant.app;

import io.github.mtrevisan.familylegacy.assistant.PlainAssistantContext;
import io.github.mtrevisan.familylegacy.externalcontext.ContextFinding;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.ui.assistant.AiContextAssistantContributor;
import io.github.mtrevisan.familylegacy.ui.assistant.AssistantIndicator;
import io.github.mtrevisan.familylegacy.ui.assistant.ResearchAssistantSettingsDialog;
import io.github.mtrevisan.familylegacy.ui.assistant.SwingAssistantContext;
import io.github.mtrevisan.familylegacy.ui.shell.ResearchAssistantPort;

import javax.swing.JComponent;
import java.awt.Window;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;


/** The Research Assistant as the main window sees it: found by the window as a service provider. */
public final class FrameAssistantPort implements ResearchAssistantPort{

	@Override
	public void install(final Supplier<FLEFModel> modelSupplier, final Supplier<FLEFModel> snapshotSupplier,
			final Supplier<String> scopeSupplier, final Supplier<String> selectionSupplier){
		DefaultResearchAssistant.getInstance().install(modelSupplier, snapshotSupplier, scopeSupplier, selectionSupplier);
	}

	@Override
	public void installRecordViewer(final Consumer<String> viewer){
		DefaultResearchAssistant.getInstance()
			.setRecordViewer(viewer);
	}

	@Override
	public void openSettings(final Window owner){
		ResearchAssistantSettingsDialog.show(owner, DefaultResearchAssistant.getInstance());
	}

	@Override
	public List<ContextFinding> findings(final FLEFModel model, final String scope){
		return AiContextAssistantContributor.toContextFindings(DefaultResearchAssistant.getInstance()
			.visibleFindings(new PlainAssistantContext(model, scope)));
	}

	@Override
	public void open(){
		DefaultResearchAssistant.getInstance().open();
	}

	@Override
	public Indicator createIndicator(final Window window, final Supplier<FLEFModel> modelSupplier,
			final Supplier<FLEFModel> snapshotSupplier, final Supplier<String> scopeSupplier,
			final BooleanSupplier modalDialogShowing){
		final AssistantIndicator indicator = new AssistantIndicator(DefaultResearchAssistant.getInstance(),
			() -> new SwingAssistantContext(window, null, modelSupplier.get(), scopeSupplier.get(), snapshotSupplier),
			modalDialogShowing);
		return new Indicator(){
			@Override
			public JComponent component(){
				return indicator.component();
			}

			@Override
			public void refreshSoon(){
				indicator.refreshSoon();
			}
		};
	}

}
