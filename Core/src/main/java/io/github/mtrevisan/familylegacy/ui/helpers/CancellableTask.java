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

import javax.swing.SwingWorker;


/**
 * Holds the background task of a component that must run only one at a time: starting a new one cancels the previous one, and
 * the one in progress is cancelled when the component goes away.
 * <p>Not thread-safe: to be used from the event dispatch thread.</p>
 */
public final class CancellableTask{

	private SwingWorker<?, ?> worker;


	/** Cancels (interrupting it) the task in progress, if any. */
	public void cancel(){
		if(worker != null){
			worker.cancel(true);
			worker = null;
		}
	}

	/** Cancels the task in progress, if any, remembers the new one and starts it. */
	public void start(final SwingWorker<?, ?> next){
		cancel();

		worker = next;
		next.execute();
	}

}
