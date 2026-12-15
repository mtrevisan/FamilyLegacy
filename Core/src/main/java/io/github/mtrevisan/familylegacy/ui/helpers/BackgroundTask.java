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
package io.github.mtrevisan.familylegacy.ui.helpers;

import javax.swing.SwingUtilities;
import java.awt.Cursor;
import java.awt.EventQueue;
import java.awt.SecondaryLoop;
import java.awt.Toolkit;
import java.awt.Window;
import java.io.IOException;
import java.util.concurrent.Callable;
import java.util.function.Supplier;


/**
 * Does a slow job (decoding a big scan, rendering a page of a PDF, reading every reference of a record) away from the event
 * dispatch thread, for a caller that needs the result before it goes on: the caller waits in a secondary event loop, so the window
 * keeps painting (and shows the wait cursor) instead of freezing, and it is disabled meanwhile, so that nothing is done to it twice.
 */
public final class BackgroundTask{

	private BackgroundTask(){}


	/**
	 * @param owner	The window that waits; may be {@code null}.
	 * @param task	The job. It must not touch the user interface.
	 * @return	What the job returned.
	 * @throws IOException	What the job threw (any other exception is rethrown as it is).
	 */
	/** Like {@link #run(Window, Callable)} for a computation that throws no checked exception. */
	public static <T> T compute(final Window owner, final Supplier<T> task){
		try{
			return run(owner, task::get);
		}
		catch(final IOException ioe){
			throw new java.io.UncheckedIOException(ioe);
		}
	}

	public static <T> T run(final Window owner, final Callable<T> task) throws IOException{
		if(!EventQueue.isDispatchThread())
			return call(task);

		final Object[] outcome = new Object[2];
		final boolean wasEnabled = (owner != null && owner.isEnabled());
		final Cursor previousCursor = (owner != null? owner.getCursor(): null);
		if(owner != null){
			owner.setEnabled(false);
			owner.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
		}
		try{
			final SecondaryLoop loop = Toolkit.getDefaultToolkit()
				.getSystemEventQueue()
				.createSecondaryLoop();
			final Thread worker = new Thread(() -> {
				try{
					outcome[0] = task.call();
				}
				catch(final Throwable t){
					outcome[1] = t;
				}
				finally{
					loop.exit();
				}
			}, "background-task");
			worker.setDaemon(true);
			worker.start();
			loop.enter();
		}
		finally{
			if(owner != null){
				owner.setEnabled(wasEnabled);
				owner.setCursor(previousCursor);
			}
		}

		final Throwable failure = (Throwable)outcome[1];
		if(failure != null){
			if(failure instanceof final IOException ioe)
				throw new IOException(ioe.getMessage(), ioe);
			if(failure instanceof final RuntimeException re)
				throw re;
			if(failure instanceof final Error error)
				throw error;
			throw new IOException(failure.getMessage(), failure);
		}
		@SuppressWarnings("unchecked")
		final T result = (T)outcome[0];
		return result;
	}

	private static <T> T call(final Callable<T> task) throws IOException{
		try{
			return task.call();
		}
		catch(final IOException | RuntimeException e){
			throw e;
		}
		catch(final Exception e){
			throw new IOException(e.getMessage(), e);
		}
	}

}
