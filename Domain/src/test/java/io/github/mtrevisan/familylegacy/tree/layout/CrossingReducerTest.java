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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;


class CrossingReducerTest{

	/** A tree of the given depth where every node has the given number of children, its layers in a random order. */
	private static List<List<Graph.Node>> scrambledTree(final int depth, final int branching, final long seed){
		final Graph graph = new Graph();
		final List<List<Graph.Node>> layers = new ArrayList<>();
		List<Graph.Node> level = new ArrayList<>(List.of(graph.addNode("n0", null, false)));
		level.getFirst().setLayer(0);
		layers.add(level);
		int counter = 1;
		for(int d = 1; d <= depth; d ++){
			final List<Graph.Node> next = new ArrayList<>();
			for(final Graph.Node parent : level)
				for(int k = 0; k < branching; k ++){
					final Graph.Node child = graph.addNode("n" + (counter ++), null, false);
					child.setLayer(d);
					graph.addEdge(parent.getId(), child.getId());
					next.add(child);
				}
			layers.add(next);
			level = next;
		}
		final Random random = new Random(seed);
		for(final List<Graph.Node> layer : layers)
			Collections.shuffle(layer, random);
		return layers;
	}

	@Test
	void aTreeEndsWithNoCrossing(){
		for(long seed = 1; seed <= 20; seed ++){
			final List<List<Graph.Node>> layers = scrambledTree(5, 3, seed);

			CrossingReducer.reduceCrossings(layers);

			Assertions.assertEquals(0L, CrossingReducer.crossings(layers), "seed " + seed);
		}
	}

	@Test
	void theResultIsTheSameEveryTime(){
		final List<List<Graph.Node>> first = scrambledTree(4, 3, 7);
		final List<List<Graph.Node>> second = scrambledTree(4, 3, 7);

		CrossingReducer.reduceCrossings(first);
		CrossingReducer.reduceCrossings(second);

		for(int l = 0; l < first.size(); l ++)
			Assertions.assertEquals(first.get(l).stream().map(Graph.Node::getId).toList(), second.get(l).stream().map(Graph.Node::getId).toList());
	}

	@Test
	void crossingsAreNeverMoreThanTheStartOnes(){
		//a graph with two parents for each node of the next layer: crossings may stay, but never more than the ones of the start
		final Random random = new Random(5);
		for(int round = 0; round < 10; round ++){
			final Graph graph = new Graph();
			final List<List<Graph.Node>> layers = new ArrayList<>();
			for(int d = 0; d < 4; d ++){
				final List<Graph.Node> layer = new ArrayList<>();
				for(int i = 0; i < 8; i ++){
					final Graph.Node node = graph.addNode("n" + d + "_" + i, null, false);
					node.setLayer(d);
					layer.add(node);
					if(d > 0){
						graph.addEdge("n" + (d - 1) + "_" + random.nextInt(8), node.getId());
						graph.addEdge("n" + (d - 1) + "_" + random.nextInt(8), node.getId());
					}
				}
				layers.add(layer);
			}
			final long start = CrossingReducer.crossings(layers);

			CrossingReducer.reduceCrossings(layers);

			Assertions.assertTrue(CrossingReducer.crossings(layers) <= start, "round " + round);
		}
	}

}
