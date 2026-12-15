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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;


class BackgroundTaskTest{

	/** The job runs on another thread, the event thread goes on handling events while it waits, and the caller gets the result. */
	@Test
	void theEventThreadKeepsWorkingWhileTheJobRuns() throws Exception{
		final AtomicReference<String> jobThread = new AtomicReference<>();
		final AtomicBoolean eventHandled = new AtomicBoolean();
		final AtomicReference<String> result = new AtomicReference<>();

		SwingUtilities.invokeAndWait(() -> {
			//(queued before the wait: it is handled by the secondary loop, not after the job)
			SwingUtilities.invokeLater(() -> eventHandled.set(true));
			try{
				result.set(BackgroundTask.run(null, () -> {
					jobThread.set(Thread.currentThread().getName());
					final long end = System.nanoTime() + 300_000_000L;
					while(!eventHandled.get() && System.nanoTime() < end)
						Thread.onSpinWait();
					return "done";
				}));
			}
			catch(final IOException ioe){
				throw new AssertionError(ioe);
			}
		});

		Assertions.assertEquals("done", result.get());
		Assertions.assertTrue(eventHandled.get());
		Assertions.assertEquals("background-task", jobThread.get());
	}

	@Test
	void anIOExceptionOfTheJobReachesTheCaller() throws Exception{
		final AtomicReference<Throwable> thrown = new AtomicReference<>();

		SwingUtilities.invokeAndWait(() -> {
			try{
				BackgroundTask.run(null, () -> {
					throw new IOException("no image");
				});
			}
			catch(final Throwable t){
				thrown.set(t);
			}
		});

		Assertions.assertInstanceOf(IOException.class, thrown.get());
		Assertions.assertEquals("no image", thrown.get().getMessage());
	}

	@Test
	void offTheEventThreadTheJobJustRuns() throws IOException{
		Assertions.assertEquals(7, BackgroundTask.run(null, () -> 7));
	}

}
