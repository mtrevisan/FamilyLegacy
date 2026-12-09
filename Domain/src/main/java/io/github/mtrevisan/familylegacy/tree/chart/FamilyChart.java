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

import io.github.mtrevisan.familylegacy.io.model.readers.SexType;

import java.util.List;
import java.util.Map;


/**
 * A family chart laid out: the people with their place on the page, and the unions that join them to their children. Nothing in it
 * depends on how it is drawn (see {@link FamilyChartDrawing}).
 *
 * @param persons	The people, in rows by generation (the root is on the row of generation 0).
 * @param unions	The couples (or a lone parent) and their children, and the partners with no children.
 * @param width	The width of the page needed, in pixels.
 * @param height	The height of the page needed, in pixels.
 */
public record FamilyChart(List<Person> persons, List<Union> unions, int width, int height){

	/**
	 * @param id	The identifier of the individual.
	 * @param name	The name to show.
	 * @param info	The dates of the life.
	 * @param sex	The sex.
	 * @param generation	The generation compared to the root: negative above, positive below.
	 * @param root	Whether it is the person the chart is drawn around.
	 * @param x	The left edge.
	 * @param y	The top edge.
	 * @param width	The width of the box.
	 * @param height	The height of the box.
	 */
	public record Person(String id, String name, String info, SexType sex, int generation, boolean root, double x, double y, double width,
			double height){

		public double centerX(){
			return x + width / 2.;
		}
	}

	/**
	 * @param partners	The identifiers of the parents (or partners).
	 * @param children	The identifiers of the children.
	 */
	public record Union(List<String> partners, List<String> children, Map<String, List<Waypoint>> relays){

		/** A union whose lines all go to the row below. */
		public Union(final List<String> partners, final List<String> children){
			this(partners, children, Map.of());
		}
	}

	/**
	 * Where a line that crosses a row without a box of its own passes (the lines to a child that is more than one row under its parents).
	 *
	 * @param x	The middle of the lane the line goes through.
	 * @param y	The top of the row.
	 */
	public record Waypoint(double x, double y){}

}
