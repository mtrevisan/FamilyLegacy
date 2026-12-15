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

import io.github.mtrevisan.familylegacy.colors.ColorPalette;
import io.github.mtrevisan.familylegacy.colors.ColorRole;
import io.github.mtrevisan.familylegacy.temporal.TemporalDrawing;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;


/**
 * The shapes of a {@link FamilyChart}: a box for each person (the colour tells the sex, the one of the root has a red outline), the
 * name and the dates in it, the line between the two members of a couple, and the line from the parents to their children.
 * The shapes are the ones of {@link TemporalDrawing}, so the SVG and the PDF writers of the timelines draw them.
 */
public final class FamilyChartDrawing{

	private static final String COLOR_LINE = "#5a4e3c";
	private static final String COLOR_TEXT = "#32281e";
	private static final String COLOR_INFO = "#6e6450";
	private static final String COLOR_OUTLINE = "#8a7a5c";
	private static final int NAME_SIZE = 12;
	private static final int INFO_SIZE = 10;
	private static final double CHAR_WIDTH = 0.55;


	private FamilyChartDrawing(){}


	public static TemporalDrawing.Drawing of(final FamilyChart chart){
		final List<TemporalDrawing.Shape> shapes = new ArrayList<>();
		final Map<String, FamilyChart.Person> byId = new HashMap<>();
		for(final FamilyChart.Person person : chart.persons())
			byId.put(person.id(), person);

		//the lines first, so the boxes cover their ends
		final Map<FamilyChart.Union, Double> buses = busLevels(chart.unions(), byId);
		for(final FamilyChart.Union union : chart.unions())
			lines(union, byId, buses.getOrDefault(union, 0.), shapes);
		for(final FamilyChart.Person person : chart.persons())
			box(person, shapes);
		return new TemporalDrawing.Drawing(Math.max(1, chart.width()), Math.max(1, chart.height()), shapes);
	}

	/**
	 * The height of the horizontal segment that joins the children of each union. Families whose segments would overlap on the same row
	 * gap (one would look like the continuation of the other) get a level of their own, one under the other.
	 */
	private static Map<FamilyChart.Union, Double> busLevels(final List<FamilyChart.Union> unions, final Map<String, FamilyChart.Person> byId){
		record Span(FamilyChart.Union union, double top, double min, double max){}

		final List<Span> spans = new ArrayList<>();
		for(final FamilyChart.Union union : unions){
			double top = Double.NaN;
			double min = Double.MAX_VALUE;
			double max = -Double.MAX_VALUE;
			boolean any = false;
			for(final String id : union.partners()){
				final FamilyChart.Person person = byId.get(id);
				if(person != null){
					top = Double.isNaN(top)? person.y() + person.height(): Math.max(top, person.y() + person.height());
					min = Math.min(min, person.centerX());
					max = Math.max(max, person.centerX());
					any = true;
				}
			}
			boolean children = false;
			for(final String id : union.children()){
				final FamilyChart.Person person = byId.get(id);
				if(person != null){
					min = Math.min(min, entryX(union, person));
					max = Math.max(max, entryX(union, person));
					children = true;
				}
			}
			if(any && children)
				spans.add(new Span(union, top, min, max));
		}

		final Map<FamilyChart.Union, Double> result = new HashMap<>();
		final Map<Double, List<Span>> byGap = new TreeMap<>();
		for(final Span span : spans)
			byGap.computeIfAbsent(span.top(), key -> new ArrayList<>())
				.add(span);
		for(final Map.Entry<Double, List<Span>> gap : byGap.entrySet()){
			final List<Span> row = gap.getValue();
			row.sort(Comparator.comparingDouble(Span::min));
			//the first level where the segment does not meet the ones already there
			//(the spans come by their start: one meets the ones of a level only if it starts before the farthest end of that level, so the end
			//is all that is kept of a level)
			final List<Double> levels = new ArrayList<>();
			final Map<FamilyChart.Union, Integer> level = new HashMap<>();
			for(final Span span : row){
				int chosen = 0;
				while(chosen < levels.size() && levels.get(chosen) + 4. >= span.min())
					chosen ++;
				if(chosen == levels.size())
					levels.add(span.max());
				else
					levels.set(chosen, Math.max(levels.get(chosen), span.max()));
				level.put(span.union(), chosen);
			}
			for(final Span span : row)
				result.put(span.union(), gap.getKey() + FamilyChartBuilder.ROW_GAP * (level.get(span.union()) + 1.) / (levels.size() + 1.));
		}
		return result;
	}

	private static void lines(final FamilyChart.Union union, final Map<String, FamilyChart.Person> byId, final double level,
			final List<TemporalDrawing.Shape> shapes){
		final List<FamilyChart.Person> partners = new ArrayList<>();
		for(final String id : union.partners())
			if(byId.containsKey(id))
				partners.add(byId.get(id));
		partners.sort(Comparator.comparingDouble(FamilyChart.Person::x));
		if(partners.isEmpty())
			return;

		//where the children hang from: the middle of the link between the partners that are side by side, otherwise the parents
		final List<Double> fromX = new ArrayList<>();
		double fromY = partners.getFirst().y() + partners.getFirst().height();
		boolean linked = false;
		for(int i = 0; i + 1 < partners.size(); i ++){
			final FamilyChart.Person left = partners.get(i);
			final FamilyChart.Person right = partners.get(i + 1);
			if(left.generation() == right.generation() && Math.abs(right.x() - (left.x() + left.width())) < 40.){
				final double y = left.y() + left.height() / 2.;
				shapes.add(new TemporalDrawing.Line(left.x() + left.width(), y, right.x(), y, COLOR_LINE));
				fromX.add((left.x() + left.width() + right.x()) / 2.);
				linked = true;
			}
		}
		if(union.children().isEmpty())
			return;

		final double midY = partners.getFirst().y() + partners.getFirst().height() / 2.;
		final double busY = (level > 0.? level: fromY + FamilyChartBuilder.ROW_GAP / 2.);
		final List<Double> sources = new ArrayList<>();
		if(linked && partners.size() == 2){
			sources.add(fromX.getFirst());
			shapes.add(new TemporalDrawing.Line(fromX.getFirst(), midY, fromX.getFirst(), busY, COLOR_LINE));
		}
		else
			for(final FamilyChart.Person partner : partners){
				sources.add(partner.centerX());
				shapes.add(new TemporalDrawing.Line(partner.centerX(), partner.y() + partner.height(), partner.centerX(),
					busY, COLOR_LINE));
			}
		double minX = sources.stream().mapToDouble(Double::doubleValue).min().orElse(0.);
		double maxX = sources.stream().mapToDouble(Double::doubleValue).max().orElse(0.);
		for(final String childId : union.children()){
			final FamilyChart.Person child = byId.get(childId);
			if(child == null)
				continue;

			final List<FamilyChart.Waypoint> relays = union.relays().get(childId);
			if(relays == null || relays.isEmpty())
				shapes.add(new TemporalDrawing.Line(child.centerX(), busY, child.centerX(), child.y(), COLOR_LINE));
			else
				relay(relays, busY, child, shapes);
			minX = Math.min(minX, entryX(union, child));
			maxX = Math.max(maxX, entryX(union, child));
		}
		if(maxX > minX)
			shapes.add(new TemporalDrawing.Line(minX, busY, maxX, busY, COLOR_LINE));
	}

	/** Where the line to a child leaves the segment that joins the children: over the child, or over the first lane if it comes from far. */
	private static double entryX(final FamilyChart.Union union, final FamilyChart.Person child){
		final List<FamilyChart.Waypoint> relays = union.relays().get(child.id());
		return (relays == null || relays.isEmpty()? child.centerX(): relays.getFirst().x());
	}

	/** The line goes down through a lane in each row between, and from the middle of the space under the row to the next lane or to the child. */
	private static void relay(final List<FamilyChart.Waypoint> lanes, final double busY, final FamilyChart.Person child,
			final List<TemporalDrawing.Shape> shapes){
		double fromY = busY;
		double fromX = lanes.getFirst().x();
		for(int i = 0; i < lanes.size(); i ++){
			final FamilyChart.Waypoint lane = lanes.get(i);
			final double bottom = lane.y() + child.height();
			if(lane.x() != fromX)
				shapes.add(new TemporalDrawing.Line(fromX, fromY, lane.x(), fromY, COLOR_LINE));
			shapes.add(new TemporalDrawing.Line(lane.x(), fromY, lane.x(), bottom, COLOR_LINE));
			fromX = lane.x();
			fromY = bottom + FamilyChartBuilder.ROW_GAP / 2.;
			shapes.add(new TemporalDrawing.Line(lane.x(), bottom, lane.x(), fromY, COLOR_LINE));
		}
		if(child.centerX() != fromX)
			shapes.add(new TemporalDrawing.Line(fromX, fromY, child.centerX(), fromY, COLOR_LINE));
		shapes.add(new TemporalDrawing.Line(child.centerX(), fromY, child.centerX(), child.y(), COLOR_LINE));
	}

	private static void box(final FamilyChart.Person person, final List<TemporalDrawing.Shape> shapes){
		final String fill = switch(person.sex()){
			case MALE -> ColorPalette.hex(ColorRole.SEX_MALE);
			case FEMALE -> ColorPalette.hex(ColorRole.SEX_FEMALE);
			case UNKNOWN -> ColorPalette.hex(ColorRole.SEX_UNKNOWN);
		};
		final List<TemporalDrawing.Shape> parts = new ArrayList<>(3);
		parts.add(new TemporalDrawing.Rect(person.x(), person.y(), person.width(), person.height(), 6., fill, 1.,
			(person.root()? ColorPalette.hex(ColorRole.CHART_ROOT): COLOR_OUTLINE), false));
		parts.add(new TemporalDrawing.Text(person.x() + 8., person.y() + (person.info().isEmpty()? person.height() / 2. + 4.: 19.), NAME_SIZE, COLOR_TEXT, false, false,
			fit(person.name(), person.width() - 16., NAME_SIZE)));
		if(!person.info().isEmpty())
			parts.add(new TemporalDrawing.Text(person.x() + 8., person.y() + 36., INFO_SIZE, COLOR_INFO, false, false,
				fit(person.info(), person.width() - 16., INFO_SIZE)));
		shapes.add(new TemporalDrawing.Group(person.name() + (person.info().isEmpty()? "": "  " + person.info()), parts));
	}

	/** The text cut, with an ellipsis, to the width. */
	static String fit(final String text, final double width, final int size){
		final int chars = (int)Math.max(1, width / (size * CHAR_WIDTH));
		if(text.length() <= chars)
			return text;

		//(not in the middle of a character made of two chars)
		int end = Math.max(1, chars - 1);
		if(end < text.length() && Character.isLowSurrogate(text.charAt(end)) && Character.isHighSurrogate(text.charAt(end - 1)))
			end --;
		return text.substring(0, Math.max(1, end)) + "…";
	}

}
