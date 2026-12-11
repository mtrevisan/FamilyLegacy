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
package io.github.mtrevisan.familylegacy.chronomap;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.PlaceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;


/** The pause that the resolver keeps between two requests to the geocoding service (one request a second at most). */
class PlaceCoordinateResolverRateLimitTest{

	private static final long INTERVAL = PlaceCoordinateResolver.MIN_REQUEST_INTERVAL_MS;
	/** The tolerance of the clock and of the sleep. */
	private static final long SLACK = 60;


	private static PlaceCoordinateResolver resolver(){
		return new PlaceCoordinateResolver(new FLEFModel(), null);
	}


	@Test
	void theIntervalIsNotLessThanTheOneOfThePolicyOfTheService(){
		Assertions.assertTrue(INTERVAL >= 1000);
	}

	@Test
	void theFirstRequestDoesNotWait(){
		final PlaceCoordinateResolver resolver = resolver();

		final long start = System.nanoTime();
		Assertions.assertTrue(resolver.enforceRateLimit());

		Assertions.assertTrue((System.nanoTime() - start) / 1_000_000 < INTERVAL / 2);
	}

	@Test
	void theSecondRequestWaitsForTheInterval(){
		final PlaceCoordinateResolver resolver = resolver();
		Assertions.assertTrue(resolver.enforceRateLimit());

		final long start = System.currentTimeMillis();
		Assertions.assertTrue(resolver.enforceRateLimit());

		Assertions.assertTrue(System.currentTimeMillis() - start >= INTERVAL - SLACK);
	}

	@Test
	void requestsFromManyThreadsAreSpacedByTheInterval() throws InterruptedException{
		final PlaceCoordinateResolver resolver = resolver();
		final List<Long> done = Collections.synchronizedList(new ArrayList<>());
		final List<Thread> threads = new ArrayList<>();
		for(int i = 0; i < 3; i ++){
			final Thread thread = new Thread(() -> {
				if(resolver.enforceRateLimit())
					done.add(System.currentTimeMillis());
			});
			threads.add(thread);
		}
		threads.forEach(Thread::start);
		for(final Thread thread : threads)
			thread.join();

		Assertions.assertEquals(3, done.size());
		final List<Long> sorted = done.stream().sorted().toList();
		for(int i = 1; i < sorted.size(); i ++)
			Assertions.assertTrue(sorted.get(i) - sorted.get(i - 1) >= INTERVAL - SLACK,
				"the requests " + (i - 1) + " and " + i + " were " + (sorted.get(i) - sorted.get(i - 1)) + " ms apart");
	}

	@Test
	void aWaitingThreadThatIsInterruptedDoesNotSendTheRequest(){
		final PlaceCoordinateResolver resolver = resolver();
		Assertions.assertTrue(resolver.enforceRateLimit());

		Thread.currentThread().interrupt();
		final boolean mayGoOn = resolver.enforceRateLimit();
		final boolean stillInterrupted = Thread.interrupted();

		Assertions.assertFalse(mayGoOn);
		Assertions.assertTrue(stillInterrupted, "the interruption is kept for the caller");
	}

	@Test
	void directCoordinatesOfAPlaceAreResolvedWithoutTheNetwork(){
		final FLEFModel model = new FLEFModel();
		model.addRecord(FLEFRecord.createMainRecord("P1", PlaceReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(PlaceReader.TAG_LOCATION)
				.addChild(FLEFRecord.createChildWithTagAndValue(PlaceReader.TAG_COORDINATES, "45.4408, 12.3155"))));
		model.addRecord(FLEFRecord.createMainRecord("P2", PlaceReader.TYPE));

		final PlaceCoordinateResolver resolver = new PlaceCoordinateResolver(model, null);

		final PlaceCoordinateResolver.Resolved resolved = resolver.resolve("P1");
		Assertions.assertNotNull(resolved);
		Assertions.assertEquals(PlaceCoordinateResolver.Source.DIRECT, resolved.source());
		Assertions.assertEquals(45.4408, resolved.coordinate().latitude(), 1e-9);
		Assertions.assertNull(resolver.resolve("P2"));
		Assertions.assertNull(resolver.resolve(null));
		Assertions.assertEquals(1, resolver.cachedCount());
	}

}
