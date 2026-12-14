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
package io.github.mtrevisan.familylegacy.privacy;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.preferences.AppPreferences;

import java.lang.ref.SoftReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;


/**
 * The application-wide privacy policy and the filter built on it.
 * <p>
 * The policy ({@link PrivacyPolicy#SHOW_ALL} by default) is persisted in {@link AppPreferences} and decides which records
 * the views and the searches hide; the level of each record is the <em>effective</em> one computed by
 * {@link PrivacyResolver}. Editors are never filtered.
 * <p>
 * The levels computed for a model are cached while its {@link FLEFModel#modificationStamp()} does not change: any edit of the model (a
 * record added or removed, a field changed, e.g. a privacy block) drops them. {@link #invalidate()} drops it by hand.
 */
public final class PrivacyService{

	private static final List<Runnable> LISTENERS = new CopyOnWriteArrayList<>();

	/** Read from the preferences at the first use, not when the class is loaded. */
	private static PrivacyPolicy policy;
	/**
	 * The resolvers of the last models asked for, the most recent first. More than one: the model of the file is read by the event
	 * dispatch thread, and the copies of it (see {@code ModelHistory.readOnlyView()}) by the threads that compute away from it, at the
	 * same time; with a single slot each thread would drop the resolver of the other at every call, and rebuild it.
	 */
	private static final int CACHE_SIZE = 3;
	private static final List<SoftReference<CachedResolver>> CACHE = new ArrayList<>(CACHE_SIZE);


	private record CachedResolver(FLEFModel model, long stamp, PrivacyResolver resolver){}


	private PrivacyService(){}


	/** @return the policy persisted in the preferences, or {@link PrivacyPolicy#SHOW_ALL} when unset or unknown */
	private static PrivacyPolicy persistedPolicy(){
		try{
			final String name = AppPreferences.getInstance()
				.privacyPolicyName();
			return (name != null? PrivacyPolicy.valueOf(name): PrivacyPolicy.SHOW_ALL);
		}
		catch(final IllegalArgumentException ignored){
			return PrivacyPolicy.SHOW_ALL;
		}
	}


	public static synchronized PrivacyPolicy policy(){
		if(policy == null)
			policy = persistedPolicy();
		return policy;
	}

	/** Changes the policy, persists it, and notifies the listeners so that the views can refresh. */
	public static void setPolicy(final PrivacyPolicy newPolicy){
		Objects.requireNonNull(newPolicy, "newPolicy");

		synchronized(PrivacyService.class){
			if(newPolicy == policy())
				return;

			policy = newPolicy;
		}
		AppPreferences.getInstance()
			.setPrivacyPolicyName(newPolicy.name());
		fireChanged();
	}

	/** Registers a listener called when the policy changes or the cache has been invalidated. */
	public static void addListener(final Runnable listener){
		LISTENERS.add(Objects.requireNonNull(listener, "listener"));
	}

	public static void removeListener(final Runnable listener){
		LISTENERS.remove(listener);
	}

	/** Drops the cached levels: to be called after an edit of a record. */
	public static synchronized void invalidate(){
		CACHE.clear();
	}

	private static void fireChanged(){
		for(final Runnable listener : LISTENERS)
			listener.run();
	}


	/** The resolver of the model, cached while the model does not change. */
	public static PrivacyResolver resolver(final FLEFModel model){
		//(read before the resolver is built: a change made while it is built makes it stale at the next call)
		final long stamp = model.modificationStamp();
		synchronized(PrivacyService.class){
			final PrivacyResolver cached = cachedResolver(model, stamp);
			if(cached != null)
				return cached;
		}

		//built outside the lock: the event dispatch thread must not wait for a build that is going on in a background thread (at worst,
		//two threads build the same resolver, and the last one stays)
		final PrivacyResolver resolver = new PrivacyResolver(model);
		synchronized(PrivacyService.class){
			removeCached(model);
			CACHE.addFirst(new SoftReference<>(new CachedResolver(model, stamp, resolver)));
			while(CACHE.size() > CACHE_SIZE)
				CACHE.removeLast();
		}
		return resolver;
	}

	private static PrivacyResolver cachedResolver(final FLEFModel model, final long stamp){
		for(int i = 0; i < CACHE.size(); i ++){
			final CachedResolver cached = CACHE.get(i).get();
			if(cached == null){
				//reclaimed by the memory manager
				CACHE.remove(i --);
				continue;
			}
			if(cached.model() == model && cached.stamp() == stamp){
				if(i > 0){
					final SoftReference<CachedResolver> reference = CACHE.remove(i);
					CACHE.addFirst(reference);
				}
				return cached.resolver();
			}
		}
		return null;
	}

	private static void removeCached(final FLEFModel model){
		CACHE.removeIf(reference -> {
			final CachedResolver cached = reference.get();
			return (cached == null || cached.model() == model);
		});
	}

	/** Whether the record is shown under the current policy. A {@code null} record is not visible. */
	public static boolean isVisible(final FLEFModel model, final FLEFRecord record){
		//the policy that shows everything hides nothing: the level of the record (which indexes the model) need not be found
		if(policy() == PrivacyPolicy.SHOW_ALL)
			return (record != null);

		return (record != null && !policy().hides(resolver(model).effectiveLevel(record)));
	}

	/** Whether the record is hidden under the current policy; a {@code null} record is not hidden. */
	public static boolean isHidden(final FLEFModel model, final FLEFRecord record){
		return (record != null && !isVisible(model, record));
	}

	/** The records that are shown under the current policy, in the same order. */
	public static List<FLEFRecord> visible(final FLEFModel model, final List<FLEFRecord> records){
		if(policy() == PrivacyPolicy.SHOW_ALL)
			return records;

		return records.stream()
			.filter(record -> isVisible(model, record))
			.toList();
	}

}
