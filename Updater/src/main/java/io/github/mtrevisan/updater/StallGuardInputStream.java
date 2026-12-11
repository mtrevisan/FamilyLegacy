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
package io.github.mtrevisan.updater;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.time.Duration;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;


/**
 * Closes the underlying stream if a single read waits longer than a timeout, so that a stalled connection fails (with an
 * {@link IOException}) instead of blocking forever: the timeout of the HTTP request only covers the headers.
 */
final class StallGuardInputStream extends FilterInputStream{

	private static final ScheduledThreadPoolExecutor WATCHDOG = new ScheduledThreadPoolExecutor(1, task -> {
		final Thread thread = new Thread(task, "updater-stall-guard");
		thread.setDaemon(true);
		return thread;
	});
	static{
		//(a read arms a guard and cancels it as soon as it ends: without this the canceled ones stay queued until their time is up)
		WATCHDOG.setRemoveOnCancelPolicy(true);
	}


	private final long timeoutMillis;
	private volatile boolean stalled;


	StallGuardInputStream(final InputStream in, final Duration timeout){
		super(in);

		timeoutMillis = timeout.toMillis();
	}

	@Override
	public int read() throws IOException{
		final Guard guard = arm();
		try{
			return super.read();
		}
		catch(final IOException e){
			throw translate(e);
		}
		finally{
			guard.finish();
		}
	}

	@Override
	public int read(final byte[] buffer, final int offset, final int length) throws IOException{
		final Guard guard = arm();
		try{
			return super.read(buffer, offset, length);
		}
		catch(final IOException e){
			throw translate(e);
		}
		finally{
			guard.finish();
		}
	}

	/** @return	The number of guards waiting (for the tests). */
	static int pendingGuards(){
		return WATCHDOG.getQueue().size();
	}

	/**
	 * The watch of one read. A guard that fires after its read has ended (between the end of the read and the cancel) must not close the
	 * stream: the read was not stalled, and the next one would fail, and be reported as a stall.
	 */
	private final class Guard{

		private ScheduledFuture<?> future;
		private boolean finished;


		private synchronized void fire(){
			if(finished)
				return;

			stalled = true;
			try{
				in.close();
			}
			catch(final IOException ignored){
				//nothing more to do
			}
		}

		private synchronized void finish(){
			finished = true;
			if(future != null)
				future.cancel(false);
		}

	}

	private Guard arm(){
		final Guard guard = new Guard();
		synchronized(guard){
			guard.future = WATCHDOG.schedule(guard::fire, timeoutMillis, TimeUnit.MILLISECONDS);
		}
		return guard;
	}

	private IOException translate(final IOException e){
		if(!stalled)
			return e;

		final InterruptedIOException timeout = new InterruptedIOException("The connection stalled for more than " + timeoutMillis + " ms");
		timeout.initCause(e);
		return timeout;
	}

}
