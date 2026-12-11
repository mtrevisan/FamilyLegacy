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
package io.github.mtrevisan.familylegacy.ui.undo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;
import javax.swing.undo.UndoManager;
import javax.swing.undo.UndoableEdit;
import java.awt.Component;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;


/**
 * Controller to manage undo/redo history without triggering nested edit events.
 * <p>
 * Every edit can be tied to the component that produced it: this way, whoever shows the editor can tell where (in which tab) there is
 * something changed, see {@link #changedSources()}.
 * </p>
 */
public class UndoController{

	/** An undo manager that tells the edits it holds. */
	private static final class Manager extends UndoManager{

		/** The places of the edits that dropped out of the history (too old) while still in effect: they stay changed. */
		private final Set<Component> trimmedSources = Collections.newSetFromMap(new WeakHashMap<>());


		Manager(){
			setLimit(HISTORY_LIMIT);
		}

		synchronized List<UndoableEdit> snapshot(){
			return new ArrayList<>(edits);
		}

		synchronized Set<Component> trimmedSources(){
			return new LinkedHashSet<>(trimmedSources);
		}

		@Override
		protected void trimEdits(final int from, final int to){
			for(int i = from; i <= to && i < edits.size(); i ++)
				if(edits.get(i) instanceof SourcedEdit sourced && sourced.source != null && sourced.canUndo())
					trimmedSources.add(sourced.source);
			super.trimEdits(from, to);
		}

		@Override
		public synchronized void discardAllEdits(){
			super.discardAllEdits();

			trimmedSources.clear();
		}
	}

	/** An edit that remembers where it comes from, and that is merged with the ones of the same place as the wrapped edit says. */
	private static final class SourcedEdit extends AbstractUndoableEdit{
		private final UndoableEdit delegate;
		private final Component source;


		private SourcedEdit(final UndoableEdit delegate, final Component source){
			this.delegate = delegate;
			this.source = source;
		}


		@Override
		public void undo() throws CannotUndoException{
			super.undo();

			try{
				delegate.undo();
			}
			catch(final CannotUndoException cue){
				//the edit refers to a state that no longer exists (document changed programmatically): only this edit is lost
				LOGGER.warn("Cannot undo an edit, skipped: {}", cue.toString());
			}
		}

		@Override
		public void redo() throws CannotRedoException{
			super.redo();

			try{
				delegate.redo();
			}
			catch(final CannotRedoException cre){
				LOGGER.warn("Cannot redo an edit, skipped: {}", cre.toString());
			}
		}

		@Override
		public void die(){
			super.die();

			delegate.die();
		}

		@Override
		public boolean addEdit(final UndoableEdit edit){
			return (edit instanceof SourcedEdit other && other.source == source && delegate.addEdit(other.delegate));
		}

		@Override
		public boolean replaceEdit(final UndoableEdit edit){
			return (edit instanceof SourcedEdit other && other.source == source && delegate.replaceEdit(other.delegate));
		}

		@Override
		public boolean isSignificant(){
			return delegate.isSignificant();
		}

		@Override
		public String getPresentationName(){
			return delegate.getPresentationName();
		}

		@Override
		public String getUndoPresentationName(){
			return delegate.getUndoPresentationName();
		}

		@Override
		public String getRedoPresentationName(){
			return delegate.getRedoPresentationName();
		}
	}


	private static final Logger LOGGER = LoggerFactory.getLogger(UndoController.class);

	private static final int HISTORY_LIMIT = 1000;


	private final Manager undoManager = new Manager();
	private boolean isExecuting = false;
	private Runnable changeListener;


	/**
	 * @param listener	What to do after the history changed (an edit added, undone or redone, the history discarded), {@code null} for nothing.
	 */
	public void setChangeListener(final Runnable listener){
		changeListener = listener;
	}

	public boolean addEdit(final UndoableEdit edit){
		return addEdit(edit, null);
	}

	/**
	 * @param edit	The edit.
	 * @param source	The component that produced the edit ({@code null} if unknown).
	 * @return	Whether the edit was added.
	 */
	public boolean addEdit(final UndoableEdit edit, final Component source){
		if(isExecuting || edit == null)
			return false;

		final boolean added = undoManager.addEdit(new SourcedEdit(edit, source));
		fireChanged();
		return added;
	}

	public void undo() throws CannotUndoException{
		if(canUndo()){
			try{
				isExecuting = true;

				undoManager.undo();
			}
			catch(final CannotUndoException cue){
				//the history is not usable: the stack must not stay stuck
				LOGGER.warn("Cannot undo, the history is discarded: {}", cue.toString());
				undoManager.discardAllEdits();
			}
			finally{
				isExecuting = false;

				//also if an edit failed unexpectedly: the history may have changed anyway
				fireChanged();
			}
		}
	}

	public void redo() throws CannotRedoException{
		if(canRedo()){
			try{
				isExecuting = true;

				undoManager.redo();
			}
			catch(final CannotRedoException cre){
				LOGGER.warn("Cannot redo, the history is discarded: {}", cre.toString());
				undoManager.discardAllEdits();
			}
			finally{
				isExecuting = false;

				fireChanged();
			}
		}
	}

	public boolean canUndo(){
		return undoManager.canUndo();
	}

	public boolean canRedo(){
		return undoManager.canRedo();
	}

	public void discardAllEdits(){
		undoManager.discardAllEdits();
		fireChanged();
	}

	/**
	 * @return	The components that produced the edits that are in effect now (the undone ones do not count).
	 */
	public Set<Component> changedSources(){
		final Set<Component> sources = new LinkedHashSet<>(undoManager.trimmedSources());
		for(final UndoableEdit edit : undoManager.snapshot())
			if(edit instanceof SourcedEdit sourced && sourced.source != null && sourced.canUndo())
				sources.add(sourced.source);
		return sources;
	}

	private void fireChanged(){
		if(changeListener != null)
			changeListener.run();
	}

}
