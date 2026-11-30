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
package io.github.mtrevisan.familylegacy.ai.history;

import io.github.mtrevisan.familylegacy.externalcontext.HistoricalFact;
import io.github.mtrevisan.familylegacy.externalcontext.HistoricalKnowledge;
import io.github.mtrevisan.familylegacy.util.PluginLoader;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;


/**
 * The historical knowledge of the application: all the data packs that are installed, as one. A pack is a jar that has the folder
 * {@code history/<id>} and lists its id in {@code history/packs.txt} (the ones the catalog offers: Veneto, and others as they are written), or
 * a folder {@code history/<id>} beside the {@code plugins} folder (what a researcher writes for the places of their own research).
 * <p>
 * It knows no area: a place that no pack covers has no entry, and that absence is not an answer. The identifiers of the entries carry the id
 * of their pack ({@code veneto.J7}).
 * </p>
 */
public final class PackedHistory implements HistoricalKnowledge{

	private static final Logger LOGGER = LoggerFactory.getLogger(PackedHistory.class);

	private static final String INDEX = "history/packs.txt";
	private static final String FOLDER = "history";


	private final List<HistoryPack> packs;


	/** Finds the packs that are installed (in the jars of the plugins and in the folder {@code history}). */
	public PackedHistory(){
		this(discover());
	}

	/** @param packs	The packs to use. */
	PackedHistory(final List<HistoryPack> packs){
		this.packs = List.copyOf(packs);
	}


	/** @return	How many packs there are. */
	int size(){
		return packs.size();
	}

	@Override
	public String description(){
		return (packs.isEmpty()? "no historical data": String.join("; ", packs.stream()
			.map(HistoryPack::description)
			.toList()));
	}

	@Override
	public List<HistoricalFact> jurisdictions(final String place, final int year){
		return packs.stream()
			.flatMap(pack -> pack.jurisdictions(place, year).stream())
			.sorted(HistoryPack.JURISDICTION_ORDER)
			.toList();
	}

	@Override
	public List<HistoricalFact> events(final String place, final int fromYear, final int toYear){
		return packs.stream()
			.flatMap(pack -> pack.events(place, fromYear, toYear).stream())
			.sorted(HistoryPack.CHRONOLOGICAL)
			.toList();
	}

	@Override
	public List<HistoricalFact> archives(final String place, final int fromYear, final int toYear){
		return packs.stream()
			.flatMap(pack -> pack.archives(place, fromYear, toYear).stream())
			.sorted(HistoryPack.CHRONOLOGICAL)
			.toList();
	}

	@Override
	public Optional<HistoricalFact> find(final String id){
		if(StringUtils.isBlank(id))
			return Optional.empty();

		for(final HistoryPack pack : packs)
			if(id.strip().startsWith(pack.id() + "."))
				return pack.find(id);
		return Optional.empty();
	}


	/* ======================================================================
	 *                          Discovery
	 * ====================================================================== */

	private static List<HistoryPack> discover(){
		final Map<String, HistoryPack> packs = new LinkedHashMap<>();
		try{
			final Enumeration<URL> indexes = PackedHistory.class.getClassLoader().getResources(INDEX);
			while(indexes.hasMoreElements()){
				final URL index = indexes.nextElement();
				try(final InputStream is = index.openStream()){
					for(final String id : StringUtils.split(new String(is.readAllBytes(), StandardCharsets.UTF_8), "\r\n"))
						if(!id.isBlank())
							load(packs, id.strip(), () -> HistoryPack.fromResources("/history/" + id.strip() + "/", PackedHistory.class));
				}
			}
		}
		catch(final IOException e){
			LOGGER.warn("Cannot read the list of the historical data packs: {}", e.toString());
		}

		final Path plugins = PluginLoader.pluginsDirectory();
		final Path parent = (plugins != null? plugins.toAbsolutePath().getParent(): null);
		if(parent != null && Files.isDirectory(parent.resolve(FOLDER)))
			try(final Stream<Path> folders = Files.list(parent.resolve(FOLDER))){
				for(final Path folder : folders.filter(Files::isDirectory).sorted().toList())
					if(Files.exists(folder.resolve("dataset.json")))
						load(packs, folder.getFileName().toString(), () -> HistoryPack.fromDirectory(folder));
			}
			catch(final IOException e){
				LOGGER.warn("Cannot read the folder of the historical data packs: {}", e.toString());
			}
		return new ArrayList<>(packs.values());
	}

	private static void load(final Map<String, HistoryPack> packs, final String id, final java.util.function.Supplier<HistoryPack> reader){
		if(packs.containsKey(id))
			return;

		try{
			final HistoryPack pack = reader.get();
			//the first one found wins: a pack that is written by the researcher does not replace one of the catalog by taking its name
			packs.putIfAbsent(pack.id(), pack);
		}
		catch(final RuntimeException e){
			LOGGER.warn("Skipped the historical data pack {}: {}", id, e.getMessage());
		}
	}

}
