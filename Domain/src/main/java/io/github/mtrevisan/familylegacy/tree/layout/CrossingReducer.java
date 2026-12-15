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
package io.github.mtrevisan.familylegacy.tree.layout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;


/**
 * Crossing Reducer with Order Preservation (IVAPP 2022 principles).
 * Combines standard barycentric heuristic with native index preservation
 * to prevent unnecessary order flipping among non-connected or symmetric nodes.
 * <p>
 * The first order is the one the barycenter sweeps give from the native order. Then several other starts (a pure barycenter from a shuffled
 * order of each layer) are tried and the one with fewest crossings is kept; a start replaces the native one only if it crosses strictly
 * less, so a graph with no crossing to remove keeps its native order. At the end adjacent boxes are swapped where that removes crossings
 * (the "transpose" step).
 * </p>
 */
public class CrossingReducer{

	private static final int ITERATIONS = 8;

	// Alpha parameter controls order preservation weight (0 = pure barycenter, ~0.2-0.3 = strong order preservation)
	private static final double ORDER_PRESERVATION_ALPHA = 0.25;


	private CrossingReducer(){}


	/** The number of other starts. */
	private static final int STARTS = 24;
	/** Above this number of edges the other starts are not tried (the count of the crossings is quadratic). */
	private static final int MAX_EDGES_FOR_STARTS = 4000;
	private static final int TRANSPOSE_PASSES = 6;
	/** The layers with more boxes than this are not improved by swapping neighbours (the other steps still order them). */
	private static final int MAX_TRANSPOSE_LAYER = 1000;


	public static void reduceCrossings(final List<List<Graph.Node>> layers){
		sweeps(layers, ORDER_PRESERVATION_ALPHA);
		int edges = 0;
		for(final List<Graph.Node> layer : layers)
			for(final Graph.Node node : layer)
				edges += node.getOutgoing().size();
		long best = crossings(layers);
		if(best > 0 && edges <= MAX_EDGES_FOR_STARTS){
			final List<List<Graph.Node>> bestOrder = snapshot(layers);
			final List<List<Graph.Node>> native0 = snapshot(layers);
			final Random random = new Random(20261209L);
			for(int start = 0; start < STARTS && best > 0; start ++){
				for(int l = 0; l < layers.size(); l ++){
					layers.get(l).clear();
					layers.get(l).addAll(native0.get(l));
					Collections.shuffle(layers.get(l), random);
				}
				sweeps(layers, 0.);
				final long crossings = crossings(layers);
				if(crossings < best){
					best = crossings;

					bestOrder.clear();
					bestOrder.addAll(snapshot(layers));
				}
			}
			restore(layers, bestOrder);
		}
		transpose(layers);
	}

	/** The sweeps, down and up; the order with fewest crossings after any of them is the one kept (the first of them if several). */
	private static void sweeps(final List<List<Graph.Node>> layers, final double alpha){
		long best = Long.MAX_VALUE;
		List<List<Graph.Node>> bestOrder = null;
		for(int pass = 0; pass < ITERATIONS; pass ++){
			// Top-Down sweep
			for(int l = 1; l < layers.size(); l ++)
				sortLayerWithOrderPreservation(layers.get(l), layers.get(l - 1), true, alpha);
			long now = crossings(layers);
			if(now < best){
				best = now;
				bestOrder = snapshot(layers);
			}
			// Bottom-Up sweep
			for(int l = layers.size() - 2; l >= 0; l --)
				sortLayerWithOrderPreservation(layers.get(l), layers.get(l + 1), false, alpha);
			now = crossings(layers);
			if(now < best){
				best = now;
				bestOrder = snapshot(layers);
			}
			if(best == 0L)
				break;
		}
		if(bestOrder != null)
			restore(layers, bestOrder);
	}

	private static List<List<Graph.Node>> snapshot(final List<List<Graph.Node>> layers){
		final List<List<Graph.Node>> copy = new ArrayList<>(layers.size());
		for(final List<Graph.Node> layer : layers)
			copy.add(new ArrayList<>(layer));
		return copy;
	}

	private static void restore(final List<List<Graph.Node>> layers, final List<List<Graph.Node>> order){
		for(int l = 0; l < layers.size(); l ++){
			layers.get(l).clear();
			layers.get(l).addAll(order.get(l));
		}
	}

	/** The crossings of the lines between a layer and the next, summed on all the layers. */
	public static long crossings(final List<List<Graph.Node>> layers){
		long total = 0L;
		for(int l = 0; l + 1 < layers.size(); l ++)
			total += crossings(layers.get(l), layers.get(l + 1));
		return total;
	}

	private static long crossings(final List<Graph.Node> upper, final List<Graph.Node> lower){
		final Map<Graph.Node, Integer> lowerPosition = new HashMap<>(lower.size());
		for(int i = 0; i < lower.size(); i ++)
			lowerPosition.put(lower.get(i), i);
		//the lower ends of the lines, in the order of their upper ends: every inversion is a crossing
		final List<Integer> ends = new ArrayList<>();
		for(final Graph.Node node : upper){
			//(the lines that leave the same box never cross each other)
			final List<Integer> own = new ArrayList<>(node.getOutgoing().size());
			for(final Graph.Node child : node.getOutgoing()){
				final Integer position = lowerPosition.get(child);
				if(position != null)
					own.add(position);
			}
			Collections.sort(own);
			ends.addAll(own);
		}
		//inversions, counted with a Fenwick tree over the positions
		final long[] tree = new long[lower.size() + 2];
		long crossings = 0L;
		for(int a = 0; a < ends.size(); a ++){
			final int position = ends.get(a) + 1;
			long notGreater = 0L;
			for(int i = position; i > 0; i -= i & -i)
				notGreater += tree[i];
			crossings += a - notGreater;
			for(int i = position; i < tree.length; i += i & -i)
				tree[i] ++;
		}
		return crossings;
	}

	/** Two next boxes of a layer are swapped when the lines around them cross less. */
	private static void transpose(final List<List<Graph.Node>> layers){
		for(int pass = 0; pass < TRANSPOSE_PASSES; pass ++){
			boolean improved = false;
			for(int l = 0; l < layers.size(); l ++){
				final List<Graph.Node> layer = layers.get(l);
				//(each swap counts the crossings of the whole layer again: for a layer of thousands of boxes it does not end in a useful time)
				if(layer.size() > MAX_TRANSPOSE_LAYER)
					continue;

				for(int i = 0; i + 1 < layer.size(); i ++){
					final long before = around(layers, l);
					Collections.swap(layer, i, i + 1);
					if(around(layers, l) < before)
						improved = true;
					else
						Collections.swap(layer, i, i + 1);
				}
			}
			if(!improved)
				break;
		}
	}

	private static long around(final List<List<Graph.Node>> layers, final int l){
		return (l > 0? crossings(layers.get(l - 1), layers.get(l)): 0L) + (l + 1 < layers.size()? crossings(layers.get(l), layers.get(l + 1)): 0L);
	}

	private static void sortLayerWithOrderPreservation(final List<Graph.Node> layer, final List<Graph.Node> refLayer,
			final boolean lookAtIncoming, final double alpha){
		// 1. Snapshot initial positions to preserve native sequence
		final int size = layer.size();
		final Map<Graph.Node, Integer> initialPositions = new HashMap<>(size);
		for(int i = 0; i < size; i ++)
			initialPositions.put(layer.get(i), i);

		final Map<Graph.Node, Integer> refLayerPositions = new HashMap<>(refLayer.size());
		for(int i = 0; i < refLayer.size(); i ++)
			refLayerPositions.put(refLayer.get(i), i);

		// 2. Sort using weighted key combining barycenter and original index
		layer.sort((n1, n2) -> {
			final double key1 = calculateOrderPreservingKey(n1, refLayerPositions, initialPositions.get(n1),
				lookAtIncoming, alpha);
			final double key2 = calculateOrderPreservingKey(n2, refLayerPositions, initialPositions.get(n2),
				lookAtIncoming, alpha);

			int cmp = Double.compare(key1, key2);
			if(cmp == 0)
				// Tie-breaking falls back strictly to initial relative order
				return Integer.compare(initialPositions.get(n1), initialPositions.get(n2));
			return cmp;
		});
	}

	private static double calculateOrderPreservingKey(final Graph.Node node,
			final Map<Graph.Node, Integer> refLayerPositions, final int originalIndex, final boolean lookAtIncoming, final double alpha){
		final List<Graph.Node> neighbors = (lookAtIncoming? node.getIncoming(): node.getOutgoing());

		// Nodes without edges in refLayer strictly retain their original relative index
		if(neighbors.isEmpty())
			return originalIndex;

		double sum = 0.;
		int count = 0;
		for(final Graph.Node neighbor : neighbors){
			final Integer index = refLayerPositions.get(neighbor);
			if(index != null){
				sum += index;
				count ++;
			}
		}

		if(count == 0)
			return originalIndex;

		final double barycenter = sum / count;

		// Weighted blend of barycenter and original sequence index
		return (1. - alpha) * barycenter + alpha * originalIndex;
	}

}
