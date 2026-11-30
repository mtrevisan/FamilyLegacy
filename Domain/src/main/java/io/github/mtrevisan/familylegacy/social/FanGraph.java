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
package io.github.mtrevisan.familylegacy.social;

import java.util.List;


/**
 * The graph of the people around an individual (see {@link FanService#graph(String, int)}): the subject, the people of its FAN table
 * and the links between them.
 *
 * @param subjectId	the identifier of the individual the graph is about
 * @param nodes	the subject (always the first) and the people around it, the strongest first
 * @param edges	a link for each pair of people that take part together in at least one event of the subject
 */
public record FanGraph(String subjectId, List<Node> nodes, List<Edge> edges){

	/**
	 * A person of the graph.
	 *
	 * @param personId	the identifier of the person
	 * @param name	the name of the person
	 * @param kin	whether the person is a known relative of the subject (spouse, parent, child, sibling)
	 * @param score	how strong the link with the subject is (0 for the subject itself)
	 * @param sharedEvents	how many events the person shares with the subject (0 for the subject itself)
	 */
	public record Node(String personId, String name, boolean kin, int score, int sharedEvents){}

	/**
	 * A link between two people.
	 *
	 * @param firstId	the identifier of the first person
	 * @param secondId	the identifier of the second person
	 * @param sharedEvents	how many events of the subject the two take part in together
	 */
	public record Edge(String firstId, String secondId, int sharedEvents){}


	public FanGraph{
		nodes = List.copyOf(nodes);
		edges = List.copyOf(edges);
	}


	/** @return the graph of nobody */
	public static FanGraph empty(){
		return new FanGraph(null, List.of(), List.of());
	}


	/** @return whether there is nobody around the subject */
	public boolean isEmpty(){
		return nodes.size() < 2;
	}

}
