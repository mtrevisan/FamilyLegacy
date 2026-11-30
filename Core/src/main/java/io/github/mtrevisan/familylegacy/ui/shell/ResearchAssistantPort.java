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
package io.github.mtrevisan.familylegacy.ui.shell;

import io.github.mtrevisan.familylegacy.externalcontext.ContextFinding;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;

import javax.swing.JComponent;
import java.awt.Window;
import java.util.List;
import java.util.Optional;
import java.util.ServiceLoader;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;


/**
 * What the main window needs from the Research Assistant, without depending on it: the assistant depends on the editors and the views of
 * the application, so the window finds it, as a {@link ServiceLoader} provider, instead of naming it.
 */
public interface ResearchAssistantPort{

	/** The count of the findings, to show in the toolbar. */
	interface Indicator{

		/** @return the component to put in the toolbar (a click opens the assistant) */
		JComponent component();

		/** Computes the findings again, soon: it is called when the model changes. */
		void refreshSoon();

	}


	/**
	 * Makes the assistant available from every window with its shortcut.
	 *
	 * @param modelSupplier    gives the model being edited
	 * @param snapshotSupplier gives a copy of the model as it is now that nobody changes, for what is computed away from the event
	 *                         dispatch thread while the user may be editing (called on that thread)
	 * @param scopeSupplier    gives what identifies the file being edited (its path), or {@code null} if it was never saved
	 * @param selectionSupplier gives the identifier of the record selected in the view (called on the event dispatch thread), or
	 *                         {@code null} if none
	 */
	void install(Supplier<FLEFModel> modelSupplier, Supplier<FLEFModel> snapshotSupplier, Supplier<String> scopeSupplier,
		Supplier<String> selectionSupplier);

	/**
	 * Tells the assistant how to show a record in the window: it is what a finding offers with "Show in the main window".
	 *
	 * @param viewer shows the individual whose identifier it is given in the view (called on the event dispatch thread)
	 */
	default void installRecordViewer(final Consumer<String> viewer){}

	/** Opens the settings of the assistant (the indicator, the palette, the assistants that look for findings). */
	default void openSettings(final Window owner){}

	/**
	 * @param model	A copy of the model that nobody changes.
	 * @param scope	What identifies the file, or {@code null} if it was never saved.
	 * @return	The findings of the assistant about it, as the context for an AI takes them (called away from the thread that edits the model);
	 * 	none if the application has no assistant.
	 */
	default List<ContextFinding> findings(final FLEFModel model, final String scope){
		return List.of();
	}

	/** Opens the assistant on what the user is doing now. */
	void open();

	/**
	 * @param window             the window the indicator is in
	 * @param modelSupplier      gives the model being edited
	 * @param snapshotSupplier   gives a copy of the model as it is now that nobody changes (see
	 *                           {@link #install(Supplier, Supplier, Supplier, Supplier)})
	 * @param scopeSupplier      gives what identifies the file being edited, or {@code null} if it was never saved
	 * @param modalDialogShowing whether the user is busy in a modal dialog, so that the findings are not computed now
	 * @return the indicator of the findings
	 */
	Indicator createIndicator(Window window, Supplier<FLEFModel> modelSupplier, Supplier<FLEFModel> snapshotSupplier,
		Supplier<String> scopeSupplier, BooleanSupplier modalDialogShowing);

	/** @return the assistant of the application, if there is one */
	static Optional<ResearchAssistantPort> find(){
		return ServiceLoader.load(ResearchAssistantPort.class).findFirst();
	}

}
