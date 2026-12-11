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
package io.github.mtrevisan.familylegacy.ui.tools.events;

import io.github.mtrevisan.familylegacy.colors.ColorPalette;
import io.github.mtrevisan.familylegacy.colors.ColorRole;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.social.FanGraph;
import io.github.mtrevisan.familylegacy.ui.helpers.ThemeColors;
import org.apache.commons.lang3.StringUtils;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;


/**
 * Draws a {@link FanGraph}: the subject in the middle and the people of its FAN table around it, the stronger the closer and the bigger,
 * the relatives grey; a line for each link, thicker when more events are shared. A click selects a person, a double-click asks to
 * centre the graph on it.
 */
final class FanGraphPanel extends JPanel{

	static final int INNER_RING_SIZE = 10;
	private static final int MAX_LABEL = 26;
	private static final int MIN_RADIUS = 7;
	private static final int MAX_RADIUS = 17;
	private static final int SUBJECT_RADIUS = 20;
	private static final Color SUBJECT_COLOR = new Color(ColorPalette.rgb(ColorRole.FAN_SUBJECT));
	private static final Color PERSON_COLOR = new Color(ColorPalette.rgb(ColorRole.FAN_PERSON));
	private static final Color KIN_COLOR = new Color(ColorPalette.rgb(ColorRole.FAN_KIN));
	private static final Color SUBJECT_EDGE = new Color(120, 120, 120);
	private static final Color SELECTION_COLOR = new Color(ColorPalette.rgb(ColorRole.FAN_SELECTION));
	private static final Font LABEL_FONT = new Font(Font.SANS_SERIF, Font.PLAIN, 11);


	private FanGraph graph = FanGraph.empty();
	private final Map<String, Point2D> positions = new HashMap<>();
	/** The size of the panel the positions were computed for (0 if they are stale): they are the same until the graph or the size changes. */
	private int positionsWidth;
	private int positionsHeight;
	private String selectedId;
	private Consumer<String> onSelect = id -> {};
	private Consumer<String> onCentre = id -> {};


	/** The background follows the theme, also when it is changed while the window is open. */
	@Override
	public void updateUI(){
		super.updateUI();
		setBackground(ThemeColors.field());
	}

	FanGraphPanel(){
		setOpaque(true);
		setToolTipText(StringUtils.EMPTY);
		addMouseListener(new MouseAdapter(){
			@Override
			public void mouseClicked(final MouseEvent e){
				if(!SwingUtilities.isLeftMouseButton(e))
					return;

				final FanGraph.Node node = nodeAt(e.getPoint());
				if(node == null)
					return;

				if(e.getClickCount() == 2)
					onCentre.accept(node.personId());
				else{
					selectedId = node.personId();
					repaint();
					onSelect.accept(node.personId());
				}
			}
		});
	}


	/** @param onSelect	told the identifier of the person that was clicked */
	void onSelect(final Consumer<String> onSelect){
		this.onSelect = onSelect;
	}

	/** @param onCentre	told the identifier of the person that was double-clicked */
	void onCentre(final Consumer<String> onCentre){
		this.onCentre = onCentre;
	}

	void setGraph(final FanGraph graph){
		this.graph = graph;
		positionsWidth = 0;
		positionsHeight = 0;
		if(selectedId != null && graph.nodes().stream().noneMatch(node -> node.personId().equals(selectedId)))
			selectedId = null;
		repaint();
	}

	/** @return the identifier of the person selected by a click, {@code null} if none */
	String selectedId(){
		return selectedId;
	}

	void setSelectedId(final String selectedId){
		this.selectedId = selectedId;
		repaint();
	}

	@Override
	public Dimension getPreferredSize(){
		return new Dimension(700, 460);
	}

	@Override
	public String getToolTipText(final MouseEvent event){
		final FanGraph.Node node = nodeAt(event.getPoint());
		if(node == null)
			return null;
		if(node.personId().equals(graph.subjectId()))
			return node.name();

		return "<html><b>" + escape(node.name()) + "</b><br>" + escape(I18N.tf("text.fan.graph.tooltip", node.sharedEvents(), node.score()))
			+ (node.kin()? "<br>" + escape(I18N.t("text.fan.tooltip.kin")): StringUtils.EMPTY) + "</html>";
	}


	@Override
	protected void paintComponent(final Graphics g){
		super.paintComponent(g);

		final Graphics2D g2 = (Graphics2D)g.create();
		try{
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			g2.setFont(LABEL_FONT);
			if(graph.isEmpty()){
				paintEmpty(g2);
				return;
			}

			computePositions();
			paintEdges(g2);
			paintNodes(g2);
		}
		finally{
			g2.dispose();
		}
	}

	private void paintEmpty(final Graphics2D g2){
		g2.setColor(ThemeColors.muted());
		final String text = I18N.t("text.fan.graph.empty");
		final FontMetrics metrics = g2.getFontMetrics();
		g2.drawString(text, (getWidth() - metrics.stringWidth(text)) / 2, getHeight() / 2);
	}

	private void paintEdges(final Graphics2D g2){
		//the links between the people around first and thin, the ones with the subject on top
		for(final boolean subjectEdges : new boolean[]{false, true})
			for(final FanGraph.Edge edge : graph.edges()){
				final boolean subjectEdge = (edge.firstId().equals(graph.subjectId()) || edge.secondId().equals(graph.subjectId()));
				final Point2D from = positions.get(edge.firstId());
				final Point2D to = positions.get(edge.secondId());
				if(subjectEdge != subjectEdges || from == null || to == null)
					continue;

				g2.setColor(subjectEdge? SUBJECT_EDGE: (ThemeColors.isDark()? new Color(80, 95, 115): new Color(190, 205, 225)));
				g2.setStroke(new BasicStroke(Math.min(1f + (edge.sharedEvents() - 1) * (subjectEdge? 0.8f: 0.4f), subjectEdge? 6f: 3f)));
				g2.drawLine((int)from.getX(), (int)from.getY(), (int)to.getX(), (int)to.getY());
			}
	}

	private void paintNodes(final Graphics2D g2){
		final int maxScore = graph.nodes()
			.stream()
			.mapToInt(FanGraph.Node::score)
			.max()
			.orElse(1);
		final FontMetrics metrics = g2.getFontMetrics();
		for(final FanGraph.Node node : graph.nodes()){
			final Point2D position = positions.get(node.personId());
			if(position == null)
				continue;

			final int radius = radiusOf(node, maxScore);
			final int x = (int)position.getX();
			final int y = (int)position.getY();
			g2.setColor(colorOf(node));
			g2.fillOval(x - radius, y - radius, 2 * radius, 2 * radius);
			//the kind of node is also in the outline, not only in the fill: the subject has a heavy one, the relatives a dashed one
			final boolean subject = node.personId().equals(graph.subjectId());
			final float width = (node.personId().equals(selectedId) || subject? 3f: 1f);
			g2.setStroke(node.kin() && !subject? new BasicStroke(width, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10.f, new float[]{3.f, 3.f}, 0.f): new BasicStroke(width));
			g2.setColor(node.personId().equals(selectedId)? SELECTION_COLOR: ThemeColors.text());
			g2.drawOval(x - radius, y - radius, 2 * radius, 2 * radius);

			final String label = labelOf(node);
			g2.setColor(node.kin()? ThemeColors.muted(): ThemeColors.text());
			g2.drawString(label, x - metrics.stringWidth(label) / 2, y + radius + metrics.getAscent() + 1);
		}
	}

	/** Puts the subject in the middle, the strongest people on an inner ring and the others on an outer one. */
	private void computePositions(){
		if(positionsWidth == getWidth() && positionsHeight == getHeight() && !positions.isEmpty())
			return;

		positionsWidth = getWidth();
		positionsHeight = getHeight();
		positions.clear();
		final double centerX = getWidth() / 2.;
		final double centerY = getHeight() / 2.;
		final List<FanGraph.Node> nodes = graph.nodes();
		//(FanGraph guarantees that the subject is the first node, and the others come strongest first)
		positions.put(nodes.getFirst().personId(), new Point2D.Double(centerX, centerY));

		final int around = nodes.size() - 1;
		final int inner = Math.min(around, INNER_RING_SIZE);
		final int outer = around - inner;
		//(room for the labels above and below, and at the sides)
		final double maxRadius = Math.clamp(centerX - 70., 40., centerY - 34.);
		final double innerRadius = (outer > 0? maxRadius * 0.55: maxRadius * 0.8);
		for(int i = 0; i < inner; i ++)
			positions.put(nodes.get(i + 1).personId(), onCircle(centerX, centerY, innerRadius, i, inner, 0.));
		for(int i = 0; i < outer; i ++)
			positions.put(nodes.get(inner + i + 1).personId(), onCircle(centerX, centerY, maxRadius, i, outer, Math.PI / Math.max(outer, 2)));
	}

	private static Point2D onCircle(final double centerX, final double centerY, final double radius, final int index, final int count,
			final double offset){
		final double angle = -Math.PI / 2. + offset + 2. * Math.PI * index / count;
		return new Point2D.Double(centerX + radius * Math.cos(angle), centerY + radius * Math.sin(angle));
	}

	private FanGraph.Node nodeAt(final Point point){
		if(graph.isEmpty())
			return null;

		computePositions();
		final int maxScore = graph.nodes()
			.stream()
			.mapToInt(FanGraph.Node::score)
			.max()
			.orElse(1);
		for(final FanGraph.Node node : graph.nodes()){
			final Point2D position = positions.get(node.personId());
			if(position != null && position.distance(point) <= radiusOf(node, maxScore) + 2)
				return node;
		}
		return null;
	}

	private int radiusOf(final FanGraph.Node node, final int maxScore){
		if(node.personId().equals(graph.subjectId()))
			return SUBJECT_RADIUS;

		return MIN_RADIUS + (maxScore > 0? Math.round((float)(MAX_RADIUS - MIN_RADIUS) * node.score() / maxScore): 0);
	}

	private Color colorOf(final FanGraph.Node node){
		if(node.personId().equals(graph.subjectId()))
			return SUBJECT_COLOR;
		return (node.kin()? KIN_COLOR: PERSON_COLOR);
	}

	/** @return the name without the identifier in square brackets that the display text has at the end, shortened */
	static String labelOf(final FanGraph.Node node){
		String name = node.name();
		final int bracket = name.lastIndexOf(" [");
		if(bracket > 0 && name.endsWith("]"))
			name = name.substring(0, bracket);
		return StringUtils.abbreviate(name, MAX_LABEL);
	}

	private static String escape(final String text){
		return text.replace("&", "&amp;")
			.replace("<", "&lt;")
			.replace(">", "&gt;");
	}

}
