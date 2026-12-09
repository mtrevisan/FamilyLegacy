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
package io.github.mtrevisan.familylegacy.ui.components.projections.actions;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.tree.ProjectionMutator;

import java.io.File;


/**
 * Single dispatcher interface for executing UI mutations or high-level application actions.
 */
public interface ToolDispatcher{

	default String[] getRootIds(){
		return new String[2];
	}

	/** @return	{@code true} if the active projection is the ego network (the only one that can show a group as root). */
	default boolean isEgoNetworkActive(){
		return false;
	}

	/** @return	The path of the file of the open document, {@code null} if it has none (never saved). */
	default String documentPath(){
		return null;
	}

	/** Opens a FLEF file as the document, as File &gt; Open does (the unsaved changes of the open one are written first). */
	default void openFile(final File file){}

	default void editEntity(final String id){}

	default void paste(){}

	default void removeEntity(final String id){}

	default void loadRoot(final String id){}

	default void replaceModel(final FLEFModel newModel){}

	/**
	 * Replaces the model with the content of a backup: unlike {@link #replaceModel(FLEFModel)} the document loses the name of its file
	 * (a save must not overwrite it with the restored data) and counts as having unsaved changes.
	 */
	default void restoreModel(final FLEFModel restoredModel){
		replaceModel(restoredModel);
	}

	/**
	 * Asks the user what to do with the unsaved changes of the open document, before something replaces it.
	 *
	 * @return	{@code false} if the user cancelled (or saving failed): the operation must not go on.
	 */
	default boolean confirmDiscardChanges(){
		return true;
	}

	/** Runs a tool with a context built from the application as it is now (the model of an import is not the one of an older context). */
	default void runTool(final ToolOperation tool){}

	/** Asks the user whom to show (the Jump dialog). */
	default void jumpToIndividual(){}

	/**
	 * Tells that a tool has changed the open model in place (many records at once): what was changed becomes one step of the history,
	 * and the views are built again.
	 */
	default void modelChanged(){}

	/**
	 * Saves a model imported from another format as a new FLEF file, chosen by the user, and opens it.
	 *
	 * @param source	The file the model was imported from.
	 * @return	The new file, {@code null} if the save was cancelled or failed.
	 */
	default File openImported(final FLEFModel importedModel, final File source){
		return null;
	}

	/**
	 * @return	A copy of the model as it is now that nobody changes, to be read from another thread while the user goes on editing (call it
	 * 	on the event dispatch thread); {@code null} if the dispatcher has none.
	 */
	default FLEFModel readOnlyModel(){
		return null;
	}

	/**
	 * Returns the ProjectionMutator for the active projection view, if available.
	 */
	default ProjectionMutator getMutator(){
		return null;
	}

}
