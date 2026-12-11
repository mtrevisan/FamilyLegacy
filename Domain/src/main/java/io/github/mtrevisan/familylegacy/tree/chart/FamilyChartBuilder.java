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
package io.github.mtrevisan.familylegacy.tree.chart;

import io.github.mtrevisan.familylegacy.individual.IndividualSummary;
import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.tree.GenealogyRepository;
import io.github.mtrevisan.familylegacy.tree.layout.CrossingReducer;
import io.github.mtrevisan.familylegacy.tree.layout.Graph;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;


/**
 * Chooses the people of a family chart (see {@link ChartOptions}) and lays them out: one row for each generation, the ancestors above
 * and the descendants below the person, couples side by side, the children under their parents.
 * <p>
 * The people are first put where a pedigree would put them (each ancestor half a step from its child, each child under the middle of its
 * brothers and sisters); then each row is packed so that nothing overlaps, and the rows are pulled toward the people they are joined
 * to, alternately from above and from below. Nobody is drawn twice: a person who is an ancestor by two lines is one box with two
 * lines.
 * </p>
 */
public final class FamilyChartBuilder{

	public static final int BOX_WIDTH = 190;
	public static final int BOX_HEIGHT = 46;
	static final int COMPACT_HEIGHT = 30;
	/** The space between the two boxes of a couple. */
	static final int COUPLE_GAP = 14;
	/** The least space between two boxes that are not a couple. */
	static final int BLOCK_GAP = 30;
	static final int ROW_GAP = 64;
	static final int MARGIN = 24;
	private static final int PITCH = BOX_WIDTH + BLOCK_GAP;
	/** The width of the lane of a line that goes through a row. */
	private static final int RELAY_WIDTH = 12;
	private static final String RELAY_PREFIX = "__relay_";
	private static final int ITERATIONS = 8;

	private final GenealogyRepository repository;
	private final ChartOptions options;

	/** The generation of each person of the chart, in the order they were found. */
	private final Map<String, Integer> generation = new LinkedHashMap<>();
	private final Set<String> ancestorLine = new HashSet<>();
	/** The person next to whom each collateral or partner was found. */
	private final Map<String, String> anchor = new HashMap<>();
	private final Map<String, List<String>> parentsCache = new HashMap<>();
	/** The parents of each person that are in the chart. */
	private final Map<String, List<String>> parentsIn = new HashMap<>();
	private final Map<String, List<String>> childrenIn = new HashMap<>();
	private final Map<String, Set<String>> partnerLinks = new HashMap<>();
	private final Map<String, Double> centerX = new HashMap<>();
	/** Who is in the row above and joined to each box (a parent, or the last place of a line that comes from farther). */
	private final Map<String, List<String>> upper = new HashMap<>();
	private final Map<String, List<String>> lower = new HashMap<>();
	/** The places, from the top, of the line that goes to a child that is more than one row under its parents. */
	private final Map<String, List<String>> chains = new HashMap<>();
	/** The Ahnentafel number of the people of the direct line. */
	private final Map<String, Long> numbers = new HashMap<>();


	private FamilyChartBuilder(final GenealogyRepository repository, final ChartOptions options){
		this.repository = repository;
		this.options = options;
	}


	/**
	 * @param repository	The relationships of the file.
	 * @param options	What to draw.
	 * @return	The chart: with no people if the root does not exist.
	 */
	public static FamilyChart build(final GenealogyRepository repository, final ChartOptions options){
		return new FamilyChartBuilder(repository, options).run();
	}


	private FamilyChart run(){
		final boolean selection = (options.people() != null);
		if(selection? options.people().isEmpty(): (options.rootId() == null || repository.getIndividualData(options.rootId()) == null))
			return new FamilyChart(List.of(), List.of(), 0, 0);

		if(selection)
			collectSelection();
		else{
			collect();
			numberAncestors();
		}
		if(generation.isEmpty())
			return new FamilyChart(List.of(), List.of(), 0, 0);
		link();
		final List<FamilyChart.Union> unions = unions();
		final Map<Integer, List<Block>> rows = blocks();
		place(rows);
		return assemble(rows, unions);
	}


	/* ======================================================================
	 *                          Who is in the chart
	 * ====================================================================== */

	private List<String> parentsOf(final String id){
		return parentsCache.computeIfAbsent(id, key -> {
			final GenealogyRepository.ParentSet set = repository.getSelectedParentSet(key);
			if(set == null)
				return List.of();

			final List<String> ids = new ArrayList<>(2);
			for(final FLEFRecord parent : set.parents())
				if(parent.getId() != null && !ids.contains(parent.getId()))
					ids.add(parent.getId());
			//the father comes first
			ids.sort(Comparator.comparingInt(parent -> sexRank(sexOf(parent))));
			return ids;
		});
	}

	private SexType sexOf(final String id){
		final IndividualSummary summary = repository.getIndividualData(id);
		return (summary != null && summary.getSex() != null? summary.getSex(): SexType.UNKNOWN);
	}

	private static int sexRank(final SexType sex){
		return switch(sex){
			case MALE -> 0;
			case FEMALE -> 1;
			case UNKNOWN -> 2;
		};
	}

	/**
	 * The people of a given set: the row of each is one more than the lowest row that has all its parents in the set, and a couple is on
	 * the same row.
	 */
	private void collectSelection(){
		final List<String> ids = new ArrayList<>();
		for(final String id : options.people())
			if(repository.getIndividualData(id) != null)
				ids.add(id);
		ids.sort(Comparator.naturalOrder());
		final Map<String, Integer> rank = new HashMap<>();
		for(final String id : ids)
			rank.put(id, 0);
		//the longest chain of parents decides, a couple takes the lower one; the passes are bounded in case of a loop in the data
		for(int pass = 0; pass <= ids.size(); pass ++){
			boolean changed = false;
			for(final String id : ids){
				int row = rank.get(id);
				for(final String parent : parentsOf(id))
					if(rank.containsKey(parent))
						row = Math.max(row, rank.get(parent) + 1);
				for(final String partner : repository.getPartnerIds(id))
					if(rank.containsKey(partner))
						row = Math.max(row, rank.get(partner));
				if(row != rank.get(id)){
					rank.put(id, row);
					changed = true;
				}
			}
			if(!changed)
				break;
		}
		for(final String id : ids)
			generation.put(id, rank.get(id));
		addPartners();
	}

	private void collect(){
		final String root = options.rootId();
		generation.put(root, 0);
		ancestorLine.add(root);

		List<String> level = List.of(root);
		for(int depth = 1; depth <= options.ancestors() && !level.isEmpty(); depth ++){
			final List<String> next = new ArrayList<>();
			for(final String id : level)
				for(final String parent : parentsOf(id))
					if(!generation.containsKey(parent)){
						generation.put(parent, -depth);
						ancestorLine.add(parent);
						next.add(parent);
					}
			level = next;
		}

		final List<String> collaterals = new ArrayList<>();
		if(options.collaterals() != ChartOptions.Collaterals.NONE)
			for(final String id : new ArrayList<>(ancestorLine))
				for(final String parent : parentsOf(id))
					if(generation.containsKey(parent))
						for(final FLEFRecord child : repository.getChildren(parent)){
							final String childId = child.getId();
							if(childId != null && !generation.containsKey(childId)){
								generation.put(childId, generation.get(id));
								anchor.put(childId, id);
								collaterals.add(childId);
							}
						}

		addDescendants(root);
		if(options.collaterals() == ChartOptions.Collaterals.COUSINS)
			for(final String collateral : collaterals)
				addDescendants(collateral);

		addPartners();
	}

	/** The partners of the people already in the chart, if asked, and their parents. */
	private void addPartners(){
		final List<String> added = new ArrayList<>();
		if(options.partners())
			for(final String id : new ArrayList<>(generation.keySet()))
				for(final String partner : repository.getPartnerIds(id))
					if(!generation.containsKey(partner)){
						generation.put(partner, generation.get(id));
						anchor.put(partner, id);
						added.add(partner);
					}
		if(options.partners() && options.inLaws())
			for(final String partner : added)
				for(final String parent : parentsOf(partner))
					if(!generation.containsKey(parent)){
						generation.put(parent, generation.get(partner) - 1);
						anchor.put(parent, partner);
					}
	}

	private void numberAncestors(){
		numbers.put(options.rootId(), 1L);
		final Deque<String> pending = new ArrayDeque<>();
		pending.add(options.rootId());
		while(!pending.isEmpty()){
			final String id = pending.poll();
			final long number = numbers.get(id);
			//the line is too long for the number to fit a long (more than 62 generations): its ancestors are left unnumbered
			if(number > (Long.MAX_VALUE - 1L) / 2L)
				continue;
			final List<String> up = new ArrayList<>();
			for(final String parent : parentsOf(id))
				if(ancestorLine.contains(parent) && generation.get(parent) == generation.get(id) - 1)
					up.add(parent);
			for(int i = 0; i < up.size(); i ++){
				final SexType sex = sexOf(up.get(i));
				final long parentNumber = (up.size() == 1? 2L * number + (sex == SexType.FEMALE? 1: 0): 2L * number + i);
				if(!numbers.containsKey(up.get(i)) || numbers.get(up.get(i)) > parentNumber){
					numbers.put(up.get(i), parentNumber);
					pending.add(up.get(i));
				}
			}
		}
	}

	private void addDescendants(final String start){
		final Deque<String> pending = new ArrayDeque<>();
		pending.add(start);
		while(!pending.isEmpty()){
			final String id = pending.poll();
			final int next = generation.get(id) + 1;
			if(next > options.descendants())
				continue;

			for(final FLEFRecord child : repository.getChildren(id)){
				final String childId = child.getId();
				if(childId != null && !generation.containsKey(childId)){
					generation.put(childId, next);
					anchor.put(childId, id);
					pending.add(childId);
				}
			}
		}
	}

	/** Which of the parents of each person, and which partners, are in the chart. */
	private void link(){
		for(final String id : generation.keySet()){
			final List<String> in = new ArrayList<>(2);
			for(final String parent : parentsOf(id))
				if(generation.containsKey(parent) && generation.get(parent) < generation.get(id))
					in.add(parent);
			parentsIn.put(id, in);
			for(final String parent : in)
				childrenIn.computeIfAbsent(parent, key -> new ArrayList<>())
					.add(id);
		}
		for(final String id : generation.keySet())
			for(final String partner : repository.getPartnerIds(id))
				if(generation.containsKey(partner) && generation.get(partner).equals(generation.get(id))){
					partnerLinks.computeIfAbsent(id, key -> new HashSet<>())
						.add(partner);
					partnerLinks.computeIfAbsent(partner, key -> new HashSet<>())
						.add(id);
				}
	}

	private List<FamilyChart.Union> unions(){
		final Map<List<String>, List<String>> partnersOf = new LinkedHashMap<>();
		final Map<List<String>, List<String>> childrenOf = new LinkedHashMap<>();
		for(final String id : generation.keySet()){
			final List<String> in = parentsIn.get(id);
			if(!in.isEmpty()){
				final List<String> key = key(in);
				partnersOf.putIfAbsent(key, in);
				childrenOf.computeIfAbsent(key, k -> new ArrayList<>())
					.add(id);
			}
		}
		for(final String id : generation.keySet())
			for(final String partner : partnerLinks.getOrDefault(id, Set.of()))
				if(id.compareTo(partner) < 0){
					final List<String> pair = List.of(id, partner);
					partnersOf.putIfAbsent(key(pair), pair);
				}

		final List<FamilyChart.Union> unions = new ArrayList<>();
		for(final Map.Entry<List<String>, List<String>> entry : partnersOf.entrySet())
			unions.add(new FamilyChart.Union(List.copyOf(entry.getValue()), List.copyOf(childrenOf.getOrDefault(entry.getKey(), List.of()))));
		return unions;
	}

	/** @return	The identifiers in order: the key of a union (a list, so that no separator can be confused with a character of an identifier). */
	private static List<String> key(final List<String> ids){
		return ids.stream()
			.sorted()
			.toList();
	}


	/* ======================================================================
	 *                          Layout
	 * ====================================================================== */

	private static boolean isRelay(final String id){
		return id.startsWith(RELAY_PREFIX);
	}

	/** People that are a couple, side by side, in the order they are drawn. */
	private static final class Block{

		final List<String> members;
		double left;

		Block(final List<String> members){
			this.members = members;
		}

		double width(){
			if(isRelay(members.getFirst()))
				return RELAY_WIDTH;
			return members.size() * BOX_WIDTH + (members.size() - 1) * COUPLE_GAP;
		}

		/** The middle of a member. */
		double centerOf(final int member){
			return (isRelay(members.get(member))? left + RELAY_WIDTH / 2.: left + member * (BOX_WIDTH + COUPLE_GAP) + BOX_WIDTH / 2.);
		}

	}

	private Map<Integer, List<Block>> blocks(){
		final Map<Integer, List<Block>> rows = new TreeMap<>();
		final Set<String> done = new HashSet<>();
		for(final String id : generation.keySet()){
			if(done.contains(id))
				continue;

			final Set<String> component = new HashSet<>();
			final Deque<String> pending = new ArrayDeque<>();
			pending.add(id);
			while(!pending.isEmpty()){
				final String current = pending.poll();
				if(component.add(current))
					pending.addAll(partnerLinks.getOrDefault(current, Set.of()));
			}
			done.addAll(component);
			rows.computeIfAbsent(generation.get(id), key -> new ArrayList<>())
				.add(new Block(orderCouple(component)));
		}
		return rows;
	}

	/** The person with most partners in the middle, the men to the left of the women. */
	private List<String> orderCouple(final Set<String> members){
		final List<String> sorted = new ArrayList<>(members);
		sorted.sort(Comparator.<String>comparingInt(id -> -partnerLinks.getOrDefault(id, Set.of()).size())
			.thenComparingInt(id -> sexRank(sexOf(id)))
			.thenComparing(Comparator.naturalOrder()));
		final Deque<String> ordered = new ArrayDeque<>();
		ordered.add(sorted.getFirst());
		for(int i = 1; i < sorted.size(); i ++){
			final String member = sorted.get(i);
			final int left = ordered.size() / 2;
			final int right = ordered.size() - 1 - left;
			if((sexOf(member) == SexType.MALE && left <= right) || (sexOf(member) != SexType.MALE && right > left))
				ordered.addFirst(member);
			else
				ordered.addLast(member);
		}
		return new ArrayList<>(ordered);
	}

	private void place(final Map<Integer, List<Block>> rows){
		initialPositions();
		addRelays(rows);
		for(final List<Block> row : rows.values())
			pack(row, null, true);

		final List<Integer> generations = new ArrayList<>(rows.keySet());
		for(int iteration = 0; iteration < ITERATIONS; iteration ++){
			final boolean down = (iteration % 2 == 0);
			final List<Integer> order = new ArrayList<>(generations);
			if(!down)
				java.util.Collections.reverse(order);
			for(final int row : order)
				pack(rows.get(row), down? upper: lower, true);
		}

		if(untangle(rows))
			//the order is now the one with fewer crossings: the places only follow it
			for(int iteration = 0; iteration < ITERATIONS; iteration ++){
				final boolean down = (iteration % 2 == 0);
				final List<Integer> order = new ArrayList<>(generations);
				if(!down)
					java.util.Collections.reverse(order);
				for(final int row : order)
					pack(rows.get(row), down? upper: lower, false);
			}
		straightenLanes(rows);
	}

	/**
	 * Puts the lanes of a line that comes from far on the vertical of its child, as near as the boxes of the row let it (a lane stays
	 * between its neighbours): the line then drops straight to the child instead of stepping sideways at each row. The boxes do not move.
	 */
	private void straightenLanes(final Map<Integer, List<Block>> rows){
		final Map<String, List<Block>> rowOf = new HashMap<>();
		final Map<String, Block> blockOf = new HashMap<>();
		for(final List<Block> row : rows.values())
			for(final Block block : row)
				if(isRelay(block.members.getFirst())){
					rowOf.put(block.members.getFirst(), row);
					blockOf.put(block.members.getFirst(), block);
				}
		for(final Map.Entry<String, List<String>> chain : chains.entrySet()){
			final double target = centerX.getOrDefault(chain.getKey(), 0.);
			for(final String relay : chain.getValue()){
				final Block block = blockOf.get(relay);
				final List<Block> row = rowOf.get(relay);
				final int index = row.indexOf(block);
				final double least = (index > 0? row.get(index - 1).left + row.get(index - 1).width() + BLOCK_GAP: -Double.MAX_VALUE);
				final double most = (index + 1 < row.size()? row.get(index + 1).left - BLOCK_GAP - block.width(): Double.MAX_VALUE);
				if(least > most)
					continue;

				block.left = Math.clamp(target - block.width() / 2., least, most);
				centerX.put(relay, block.centerOf(0));
			}
		}
	}

	/**
	 * A line to a child that is more than one row under its parents goes through a lane of its own in each row between (a box of width
	 * {@code RELAY_WIDTH}), so that it takes part in the order of the rows, is counted when lines cross, and is drawn around the boxes
	 * instead of through them.
	 */
	private void addRelays(final Map<Integer, List<Block>> rows){
		int counter = 0;
		for(final String id : new ArrayList<>(generation.keySet())){
			final int row = generation.get(id);
			final Map<Integer, List<String>> byRow = new TreeMap<>(java.util.Collections.reverseOrder());
			for(final String parent : parentsIn.get(id))
				byRow.computeIfAbsent(generation.get(parent), key -> new ArrayList<>())
					.add(parent);
			final List<String> above = new ArrayList<>();
			for(final Map.Entry<Integer, List<String>> entry : byRow.entrySet()){
				final int parentRow = entry.getKey();
				if(parentRow == row - 1){
					above.addAll(entry.getValue());
					continue;
				}

				List<String> previous = entry.getValue();
				final double fromX = entry.getValue().stream().mapToDouble(parent -> centerX.getOrDefault(parent, 0.)).average().orElse(0.);
				final double toX = centerX.getOrDefault(id, fromX);
				final List<String> chain = new ArrayList<>();
				for(int r = parentRow + 1; r < row; r ++){
					final String relay = RELAY_PREFIX + (counter ++);
					rows.computeIfAbsent(r, key -> new ArrayList<>())
						.add(new Block(new ArrayList<>(List.of(relay))));
					centerX.put(relay, fromX + (toX - fromX) * (r - parentRow) / (row - parentRow));
					upper.put(relay, previous);
					for(final String q : previous)
						lower.computeIfAbsent(q, key -> new ArrayList<>())
							.add(relay);
					previous = List.of(relay);
					chain.add(relay);
				}
				above.add(chain.getLast());
				lower.computeIfAbsent(chain.getLast(), key -> new ArrayList<>())
					.add(id);
				chains.putIfAbsent(id, chain);
			}
			upper.put(id, above);
			for(final String q : above)
				if(!isRelay(q))
					lower.computeIfAbsent(q, key -> new ArrayList<>())
						.add(id);
		}
	}

	/** The most comparisons of lines that the search for fewer crossings does; a very large chart stops with what it has got. */
	private static final long CROSSING_BUDGET = 60_000_000L;
	/** The starts of the search after the one from the order the rows have: one from the order of the Sugiyama engine, the others at random. */
	private static final int STARTS = 12;
	private long spent;

	/** An order of the rows: the boxes of each row, and the order of the members of each. */
	private record Arrangement(Map<Integer, List<Block>> order, Map<Block, List<String>> members, long crossings){}

	private static Arrangement remember(final Map<Integer, List<Block>> rows, final long crossings){
		final Map<Integer, List<Block>> order = new TreeMap<>();
		final Map<Block, List<String>> members = new HashMap<>();
		for(final Map.Entry<Integer, List<Block>> row : rows.entrySet()){
			order.put(row.getKey(), new ArrayList<>(row.getValue()));
			for(final Block block : row.getValue())
				members.put(block, new ArrayList<>(block.members));
		}
		return new Arrangement(order, members, crossings);
	}

	private static void restore(final Map<Integer, List<Block>> rows, final Arrangement arrangement){
		for(final Map.Entry<Integer, List<Block>> row : arrangement.order().entrySet()){
			rows.get(row.getKey()).clear();
			rows.get(row.getKey()).addAll(row.getValue());
			for(final Block block : row.getValue()){
				block.members.clear();
				block.members.addAll(arrangement.members().get(block));
			}
		}
	}

	private long total(final Map<Integer, List<Block>> rows, final Map<String, Double> position){
		long sum = 0L;
		for(final int g : rows.keySet())
			sum += layer(rows.get(g - 1), rows.get(g), position);
		return sum;
	}

	/**
	 * Changes the order of the boxes inside the rows, and which of the two partners is on the left, so that the lines between a row and
	 * the next cross as little as possible. It starts from the order the rows have, from the one of the Sugiyama engine of the tree view
	 * ({@link CrossingReducer}) and from a number of random orders brought to a barycenter; each start is then improved by trying every
	 * box in every place of its row and every couple turned, keeping what crosses less. The start with the fewest crossings is kept, and
	 * the first one if there is a tie.
	 *
	 * @return	Whether the order was searched (the places must then follow it).
	 */
	private boolean untangle(final Map<Integer, List<Block>> rows){
		final Map<String, Double> position = new HashMap<>();
		for(final List<Block> row : rows.values())
			positions(row, position);
		if(total(rows, position) == 0L)
			return false;

		spent = 0L;
		final List<Integer> generations = new ArrayList<>(rows.keySet());
		improve(rows, generations, position);
		Arrangement best = remember(rows, total(rows, position));
		final Random random = new Random(20261209L);
		for(int start = 0; start < STARTS && best.crossings() > 0L && spent < CROSSING_BUDGET; start ++){
			if(start == 0)
				orderLikeSugiyama(rows, generations);
			else{
				for(final List<Block> row : rows.values())
					java.util.Collections.shuffle(row, random);
				barycenters(rows, generations, position);
			}
			for(final List<Block> row : rows.values())
				positions(row, position);
			improve(rows, generations, position);
			final long crossings = total(rows, position);
			if(crossings < best.crossings())
				best = remember(rows, crossings);
		}
		restore(rows, best);
		for(final List<Block> row : rows.values())
			relayout(row);
		return true;
	}

	/** The order that the Sugiyama engine of the tree view gives to the boxes: each box goes where the mean of its members is. */
	private void orderLikeSugiyama(final Map<Integer, List<Block>> rows, final List<Integer> generations){
		final Graph graph = new Graph();
		final List<List<Graph.Node>> layers = new ArrayList<>();
		for(final int g : generations){
			final List<Graph.Node> layer = new ArrayList<>();
			for(final Block block : rows.get(g))
				for(final String member : block.members){
					final Graph.Node node = graph.addNode(member, null, isRelay(member));
					node.setLayer(layers.size());
					layer.add(node);
				}
			layers.add(layer);
		}
		for(final int g : generations)
			for(final Block block : rows.get(g))
				for(final String member : block.members)
					for(final String above : upper.getOrDefault(member, List.of()))
						graph.addEdge(above, member);
		CrossingReducer.reduceCrossings(layers);
		for(int i = 0; i < generations.size(); i ++){
			final Map<String, Integer> index = new HashMap<>();
			for(int k = 0; k < layers.get(i).size(); k ++)
				index.put(layers.get(i).get(k).getId(), k);
			final Map<Block, Double> key = new HashMap<>();
			for(final Block block : rows.get(generations.get(i)))
				key.put(block, block.members.stream().mapToDouble(index::get).average().orElse(0.));
			rows.get(generations.get(i)).sort(Comparator.comparingDouble(key::get));
		}
	}

	/** Alternate sweeps in which each box goes to the mean of the places of the boxes it is joined to (above, then below). */
	private void barycenters(final Map<Integer, List<Block>> rows, final List<Integer> generations, final Map<String, Double> position){
		for(final List<Block> row : rows.values())
			positions(row, position);
		for(int sweep = 0; sweep < 6; sweep ++){
			final boolean down = (sweep % 2 == 0);
			final List<Integer> order = new ArrayList<>(generations);
			if(!down)
				java.util.Collections.reverse(order);
			for(final int g : order){
				final List<Block> row = rows.get(g);
				final Map<Block, Double> key = new HashMap<>();
				for(int i = 0; i < row.size(); i ++){
					double sum = 0.;
					int count = 0;
					for(final String member : row.get(i).members)
						for(final String other : (down? upper: lower).getOrDefault(member, List.of()))
							if(position.containsKey(other)){
								sum += position.get(other);
								count ++;
							}
					key.put(row.get(i), (count > 0? sum / count: i));
				}
				row.sort(Comparator.comparingDouble(key::get));
				positions(row, position);
			}
		}
	}

	/** Tries each box in each place of its row, and each couple turned, keeping what lowers the crossings of the lines around the row. */
	private void improve(final Map<Integer, List<Block>> rows, final List<Integer> generations, final Map<String, Double> position){
		for(int pass = 0; pass < 8 && spent < CROSSING_BUDGET; pass ++){
			boolean improved = false;
			for(final int g : generations){
				final List<Block> row = rows.get(g);
				double cost = around(rows, g, position);
				for(int i = 0; i < row.size() && spent < CROSSING_BUDGET && cost > 0.; i ++){
					final Block block = row.get(i);
					if(block.members.size() > 1){
						java.util.Collections.reverse(block.members);
						positions(row, position);
						final double flipped = around(rows, g, position);
						if(flipped < cost){
							cost = flipped;
							improved = true;
						}
						else{
							java.util.Collections.reverse(block.members);
							positions(row, position);
						}
					}
					//the block moves to the place of the row that is best for it
					int best = i;
					for(int j = 0; j < row.size() && spent < CROSSING_BUDGET && cost > 0.; j ++){
						if(j == i)
							continue;

						final Block moved = row.remove(i);
						row.add(j, moved);
						positions(row, position);
						final double trial = around(rows, g, position);
						row.remove(j);
						row.add(i, moved);
						if(trial < cost){
							cost = trial;
							best = j;
						}
					}
					if(best != i){
						row.add(best, row.remove(i));
						improved = true;
					}
					positions(row, position);
				}
			}
			if(!improved)
				break;
		}
	}

	/** Where each person is, in the order of the row (the members of a couple a little apart). */
	private static void positions(final List<Block> row, final Map<String, Double> position){
		for(int i = 0; i < row.size(); i ++)
			for(int m = 0; m < row.get(i).members.size(); m ++)
				position.put(row.get(i).members.get(m), i + m * 0.01);
	}

	/** The boxes one after the other, from where the row began. */
	private void relayout(final List<Block> row){
		double left = Double.MAX_VALUE;
		for(final Block block : row)
			left = Math.min(left, block.left);
		for(final Block block : row){
			block.left = left;
			for(int m = 0; m < block.members.size(); m ++)
				centerX.put(block.members.get(m), block.centerOf(m));
			left += block.width() + BLOCK_GAP;
		}
	}

	/** The crossings between the row and the one above, and between the row and the one below. */
	private double around(final Map<Integer, List<Block>> rows, final int g, final Map<String, Double> position){
		return layer(rows.get(g - 1), rows.get(g), position) + layer(rows.get(g), rows.get(g + 1), position);
	}

	/** The pairs of lines between two next rows that cross: a child hangs from the middle of what is above it, as it is drawn. */
	private long layer(final List<Block> upperRow, final List<Block> lowerRow, final Map<String, Double> position){
		if(upperRow == null || lowerRow == null)
			return 0L;

		final List<double[]> edges = new ArrayList<>();
		for(final Block block : lowerRow)
			for(final String child : block.members){
				double sum = 0.;
				int count = 0;
				for(final String above : upper.getOrDefault(child, List.of()))
					if(position.containsKey(above)){
						sum += position.get(above);
						count ++;
					}
				if(count > 0)
					edges.add(new double[]{sum / count, position.get(child)});
			}
		long crossings = 0L;
		for(int a = 0; a < edges.size(); a ++){
			final double[] first = edges.get(a);
			for(int b = a + 1; b < edges.size(); b ++){
				final double[] second = edges.get(b);
				if((first[0] - second[0]) * (first[1] - second[1]) < 0.)
					crossings ++;
			}
		}
		spent += (long)edges.size() * edges.size() / 2;
		return crossings;
	}

	/** Where a pedigree, with the brothers and sisters beside each person and the children under their parents, would put everybody. */
	private void initialPositions(){
		if(options.people() != null){
			initialSelectionPositions();
			return;
		}

		final String root = options.rootId();
		int deepest = 0;
		for(final String id : ancestorLine)
			deepest = Math.max(deepest, -generation.get(id));

		centerX.put(root, 0.);
		placeAncestors(root, deepest);
		//the brothers and sisters of each person of the line, outside
		final Map<String, Integer> beside = new HashMap<>();
		for(final String id : generation.keySet()){
			final String anchorId = anchor.get(id);
			if(anchorId == null || !ancestorLine.contains(anchorId) || ancestorLine.contains(id) || centerX.containsKey(id)
					|| !generation.get(id).equals(generation.get(anchorId)))
				continue;

			final int count = beside.merge(anchorId, 1, Integer::sum);
			final double base = centerX.getOrDefault(anchorId, 0.);
			final double side = (base < 0.? -1.: (base > 0.? 1.: (count % 2 == 0? 1.: -1.)));
			centerX.put(id, base + side * ((base == 0.? (count + 1) / 2: count)) * PITCH);
		}
		for(final String id : new ArrayList<>(generation.keySet()))
			if(centerX.containsKey(id))
				placeChildren(id, new HashMap<>());
		for(final String id : generation.keySet()){
			if(centerX.containsKey(id))
				continue;

			final String anchorId = anchor.get(id);
			final double base = (anchorId != null? centerX.getOrDefault(anchorId, 0.): 0.);
			//a partner to the right, the parents of a partner above it, one on each side
			centerX.put(id, base + (generation.get(id) < (anchorId != null? generation.get(anchorId): 0)
				? (sexRank(sexOf(id)) == 0? -PITCH / 2.: PITCH / 2.): PITCH));
		}
	}

	/** Row by row: under the middle of the parents that are in the chart, otherwise in the next free place, a partner beside the other. */
	private void initialSelectionPositions(){
		final Map<Integer, Double> next = new TreeMap<>();
		final List<String> ordered = new ArrayList<>(generation.keySet());
		ordered.sort(Comparator.<String>comparingInt(generation::get)
			.thenComparing(id -> parentsIn.get(id).isEmpty()? 1: 0)
			.thenComparing(Comparator.naturalOrder()));
		for(final String id : ordered){
			final int row = generation.get(id);
			double x = Double.NaN;
			final List<String> parents = parentsIn.get(id);
			if(!parents.isEmpty() && centerX.keySet().containsAll(parents))
				x = parents.stream().mapToDouble(centerX::get).average().orElse(0.);
			else
				for(final String partner : partnerLinks.getOrDefault(id, Set.of()))
					if(centerX.containsKey(partner)){
						x = centerX.get(partner) + PITCH / 2.;
						break;
					}
			final double free = next.getOrDefault(row, 0.);
			if(Double.isNaN(x) || x < free)
				x = free;
			centerX.put(id, x);
			next.put(row, x + PITCH);
		}
	}

	private void placeAncestors(final String id, final int deepest){
		final int depth = -generation.get(id);
		final List<String> up = new ArrayList<>();
		for(final String parent : parentsIn.get(id))
			if(ancestorLine.contains(parent) && !centerX.containsKey(parent))
				up.add(parent);
		if(up.isEmpty())
			return;

		final double offset = PITCH / 2. * Math.pow(2, Math.max(0, deepest - 1 - depth));
		final double base = centerX.get(id);
		for(int i = 0; i < up.size(); i ++)
			centerX.put(up.get(i), (up.size() == 1? base: base + (i == 0? -offset: offset)));
		for(final String parent : up)
			placeAncestors(parent, deepest);
	}

	private int leaves(final String id, final Map<String, Integer> memo){
		//(not computeIfAbsent: the computation is recursive, and a map does not allow to change while it computes)
		final Integer known = memo.get(id);
		if(known != null)
			return known;

		int total = 0;
		for(final String child : childrenIn.getOrDefault(id, List.of()))
			if(!centerX.containsKey(child))
				total += leaves(child, memo);
		final int result = Math.max(1, total);
		memo.put(id, result);
		return result;
	}

	private void placeChildren(final String id, final Map<String, Integer> memo){
		final List<String> kids = new ArrayList<>();
		for(final String child : childrenIn.getOrDefault(id, List.of()))
			if(!centerX.containsKey(child))
				kids.add(child);
		if(kids.isEmpty())
			return;

		int total = 0;
		final Map<String, Integer> spans = new HashMap<>();
		for(final String kid : kids){
			final int span = leaves(kid, memo);
			spans.put(kid, span);
			total += span;
		}
		double cursor = centerX.get(id) - total * PITCH / 2.;
		for(final String kid : kids){
			final int span = spans.get(kid);
			centerX.put(kid, cursor + span * PITCH / 2.);
			cursor += span * PITCH;
		}
		for(final String kid : kids)
			placeChildren(kid, memo);
	}

	/**
	 * Puts the blocks of a row in order of where they would like to be, and as close to it as they can be without overlapping.
	 *
	 * @param toward	The people each person is pulled toward ({@code null} to keep each block where it is).
	 * @param reorder	Whether the blocks change order (otherwise only their places change).
	 */
	private void pack(final List<Block> row, final Map<String, List<String>> toward, final boolean reorder){
		final Map<Block, Double> wish = new HashMap<>();
		for(final Block block : row){
			double sum = 0.;
			int count = 0;
			if(toward != null)
				for(final String member : block.members)
					for(final String other : toward.getOrDefault(member, List.of()))
						if(centerOf(other) != null){
							sum += centerOf(other);
							count ++;
						}
			final double current = block.left + block.width() / 2.;
			wish.put(block, (count > 0? sum / count: (toward == null? meanIdeal(block): current)));
		}
		if(reorder)
			row.sort(Comparator.comparingDouble(wish::get));

		final int n = row.size();
		final double[] y = new double[n];
		double offset = 0.;
		final double[] shift = new double[n];
		for(int i = 0; i < n; i ++){
			shift[i] = offset;
			y[i] = wish.get(row.get(i)) - row.get(i).width() / 2. - offset;
			offset += row.get(i).width() + BLOCK_GAP;
		}
		final double[] fit = isotonic(y);
		for(int i = 0; i < n; i ++){
			row.get(i).left = fit[i] + shift[i];
			final Block block = row.get(i);
			for(int m = 0; m < block.members.size(); m ++)
				centerX.put(block.members.get(m), block.centerOf(m));
		}
	}

	private Double centerOf(final String id){
		return centerX.get(id);
	}

	private double meanIdeal(final Block block){
		double sum = 0.;
		for(final String member : block.members)
			sum += centerX.getOrDefault(member, 0.);
		return sum / block.members.size();
	}

	/** The nondecreasing sequence nearest to the values (least squares: pool adjacent violators). */
	private static double[] isotonic(final double[] values){
		final int n = values.length;
		final double[] sum = new double[n];
		final int[] count = new int[n];
		int blocks = 0;
		for(int i = 0; i < n; i ++){
			sum[blocks] = values[i];
			count[blocks] = 1;
			while(blocks > 0 && sum[blocks - 1] / count[blocks - 1] > sum[blocks] / count[blocks]){
				sum[blocks - 1] += sum[blocks];
				count[blocks - 1] += count[blocks];
				blocks --;
			}
			blocks ++;
		}
		final double[] result = new double[n];
		int index = 0;
		for(int b = 0; b < blocks; b ++)
			for(int k = 0; k < count[b]; k ++)
				result[index ++] = sum[b] / count[b];
		return result;
	}

	private int boxHeight(){
		return (options.compact()? COMPACT_HEIGHT: BOX_HEIGHT);
	}

	private FamilyChart assemble(final Map<Integer, List<Block>> rows, final List<FamilyChart.Union> unions){
		double minLeft = Double.MAX_VALUE;
		double maxRight = 0.;
		for(final List<Block> row : rows.values())
			for(final Block block : row){
				minLeft = Math.min(minLeft, block.left);
				maxRight = Math.max(maxRight, block.left + block.width());
			}
		final int firstRow = rows.keySet().iterator().next();
		int lastRow = firstRow;
		for(final int row : rows.keySet())
			lastRow = Math.max(lastRow, row);
		final List<FamilyChart.Person> persons = new ArrayList<>();
		final Map<String, FamilyChart.Waypoint> lanes = new HashMap<>();
		for(final Map.Entry<Integer, List<Block>> row : rows.entrySet())
			for(final Block block : row.getValue())
				for(int m = 0; m < block.members.size(); m ++){
					final String id = block.members.get(m);
					if(isRelay(id)){
						lanes.put(id, new FamilyChart.Waypoint(block.left - minLeft + MARGIN + RELAY_WIDTH / 2.,
							MARGIN + (row.getKey() - firstRow) * (boxHeight() + ROW_GAP)));
						continue;
					}
					final IndividualSummary summary = repository.getIndividualData(id);
					final String plain = (summary != null && summary.hasName() && summary.getNameText() != null && !summary.getNameText().isBlank()? summary.getNameText(): "?");
					final String name = (options.showNumbers() && numbers.containsKey(id)? numbers.get(id) + ". ": "") + plain
						+ (options.showIds()? "  [" + id + "]": "");
					final String info = (!options.compact() && summary != null && summary.getInfoText() != null? summary.getInfoText(): "");
					persons.add(new FamilyChart.Person(id, name, info, sexOf(id), row.getKey(), id.equals(options.rootId()),
						block.left - minLeft + MARGIN + m * (BOX_WIDTH + COUPLE_GAP), MARGIN + (row.getKey() - firstRow) * (boxHeight() + ROW_GAP),
						BOX_WIDTH, boxHeight()));
				}
		final int height = MARGIN * 2 + (lastRow - firstRow) * (boxHeight() + ROW_GAP) + boxHeight();
		final List<FamilyChart.Union> routed = new ArrayList<>(unions.size());
		for(final FamilyChart.Union union : unions){
			final Map<String, List<FamilyChart.Waypoint>> relays = new HashMap<>();
			for(final String child : union.children())
				if(chains.containsKey(child))
					relays.put(child, chains.get(child).stream().map(lanes::get).toList());
			routed.add(new FamilyChart.Union(union.partners(), union.children(), relays));
		}
		return new FamilyChart(List.copyOf(persons), routed, (int)Math.ceil(maxRight - minLeft + MARGIN * 2), height);
	}

}
