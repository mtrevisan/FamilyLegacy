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
package io.github.mtrevisan.familylegacy.ui.components.projections.individual;

import io.github.mtrevisan.familylegacy.individual.IndividualSummary;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.RelationshipReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.tree.SiblingsData;
import io.github.mtrevisan.familylegacy.ui.components.projections.common.BoxPanelType;
import io.github.mtrevisan.familylegacy.ui.components.projections.common.ConnectionStrokes;
import io.github.mtrevisan.familylegacy.ui.components.projections.common.TreeIcons;
import io.github.mtrevisan.familylegacy.ui.components.projections.common.TreeLayout;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import net.miginfocom.swing.MigLayout;
import org.apache.commons.lang3.StringUtils;

import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.EventQueue;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;


/**
 * UI panel representing a line of sibling individual boxes with visual indicators for descendants.
 */
public class SiblingsPanel extends JPanel{

	private static final int SIBLING_SEPARATION = 14;
	/** The distance of each of the two lines of a child that is biological of one parent only from the middle (as in the line to the parents). */
	private static final int PARALLEL_OFFSET = 2;


	private final FLEFRecord father;
	private final FLEFRecord mother;
	private final BoxPanelType boxType;
	private final boolean showPartner;
	private final TreeLayout treeLayout;

	private final FLEFModel model;

	private final List<IndividualPanel> siblingBoxes = new ArrayList<>();
	private SiblingsData data;

	private IndividualListener listener;

	// Strategy pattern for popup menu generation
	private EntityPopupMenuFactory<IndividualPanel, IndividualListener> popupMenuFactory;


	public static SiblingsPanel create(final FLEFRecord father, final FLEFRecord mother, final BoxPanelType boxType,
			final FLEFModel model, final boolean showPartner, final TreeLayout treeLayout){
		return new SiblingsPanel(father, mother, boxType, model, showPartner, treeLayout);
	}


	private SiblingsPanel(final FLEFRecord father, final FLEFRecord mother, final BoxPanelType boxType,
			final FLEFModel model, final boolean showPartner, final TreeLayout treeLayout){
		this.father = father;
		this.mother = mother;
		this.boxType = boxType;
		this.showPartner = showPartner;
		this.treeLayout = treeLayout;

		this.model = model;


		initComponents();
	}


	private void initComponents(){
		setOpaque(false);

		setLayout(new MigLayout(treeLayout == TreeLayout.VERTICAL
			? "flowx,ins " + TreeIcons.ARROW_HEIGHT + " 0 0 0,alignx center,nogrid"
			: "flowy,ins 0 0 0 " + TreeIcons.ARROW_HEIGHT + ",aligny center,nogrid",
			"[pref!]", "[]"));
	}


	@Override
	protected final void paintComponent(final Graphics g){
		super.paintComponent(g);

		if(g instanceof Graphics2D){
			final Graphics2D g2 = (Graphics2D)g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);


			//for test purposes
//			pointTest(g2);

			final Point[] enterPoints = getPaintingEnterPoints();
			if(enterPoints.length > 0){
				if(treeLayout == TreeLayout.VERTICAL){
					final int firstChildX = enterPoints[0].x;
					final int lastChildX = enterPoints[enterPoints.length - 1].x;

					// Draw horizontal connection line across siblings only if there are multiple children
					if(enterPoints.length > 1)
						g2.drawLine(firstChildX, 1,
							lastChildX, 1);

					// Draw vertical stem entering each child box
					for(int i = 0, length = enterPoints.length; i < length; i ++){
						final Point point = enterPoints[i];
						final boolean[] nonBiological = nonBiologicalParents(i);
						if(nonBiological != null){
							//biological child of one parent and not of the other: one line for each, the father on the left
							drawStem(g2, point.x - PARALLEL_OFFSET, 1, point.x - PARALLEL_OFFSET, point.y + 2, nonBiological[0]);
							drawStem(g2, point.x + PARALLEL_OFFSET, 1, point.x + PARALLEL_OFFSET, point.y + 2, nonBiological[1]);
						}
						else
							drawStem(g2, point.x, 1, point.x, point.y + 2, !isBiologicalChild(i));
					}
				}
				else{
					final int firstChildY = enterPoints[0].y;
					final int lastChildY = enterPoints[enterPoints.length - 1].y;

					// Vertical line spanning from first to last child
					if(enterPoints.length > 1)
						g2.drawLine(enterPoints[0].x, firstChildY,
							enterPoints[0].x, lastChildY);

					// Horizontal line connecting each child to the vertical bar
					for(int i = 0, length = enterPoints.length; i < length; i ++){
						final Component comp = ((Container)getComponent(i))
							.getComponent(0);

						final Point point = enterPoints[i];
						Point p = new Point(comp.getWidth(), (comp.getHeight() + TreeIcons.ARROW_HEIGHT - 1) / 2);
						p = SwingUtilities.convertPoint(comp, p, this);
						final boolean[] nonBiological = nonBiologicalParents(i);
						if(nonBiological != null){
							drawStem(g2, point.x, point.y - PARALLEL_OFFSET, p.x, point.y - PARALLEL_OFFSET, nonBiological[0]);
							drawStem(g2, point.x, point.y + PARALLEL_OFFSET, p.x, point.y + PARALLEL_OFFSET, nonBiological[1]);
						}
						else
							drawStem(g2, point.x, point.y, p.x, point.y, !isBiologicalChild(i));
					}
				}
			}

			g2.dispose();
		}
	}

	private static void drawStem(final Graphics2D g2, final int x1, final int y1, final int x2, final int y2, final boolean dashed){
		if(dashed)
			g2.setStroke(ConnectionStrokes.CONNECTION_STROKE_ADOPTED);
		g2.drawLine(x1, y1, x2, y2);
		if(dashed)
			g2.setStroke(ConnectionStrokes.CONNECTION_STROKE);
	}

	/**
	 * @return	Whether the child at position {@code idx} is not a biological child of the father and of the mother ({@code [father, mother]}),
	 * 	when the two differ (a biological child of one, adopted by the other): then each parent has a line of its own. {@code null} when
	 * 	there is one line only (the same kind of link to both, or a parent missing or not known).
	 */
	private boolean[] nonBiologicalParents(final int idx){
		if(data == null || father == null || mother == null)
			return null;

		final List<IndividualSummary> siblings = data.getSiblings();
		if(idx >= siblings.size())
			return null;

		final String childId = siblings.get(idx).getId();
		final String fatherType = data.getRelationshipType(childId, father.getId());
		final String motherType = data.getRelationshipType(childId, mother.getId());
		if(fatherType == null || motherType == null)
			return null;

		final boolean fatherNonBiological = !RelationshipReader.isTypeBiologicalChild(fatherType);
		final boolean motherNonBiological = !RelationshipReader.isTypeBiologicalChild(motherType);
		return (fatherNonBiological != motherNonBiological? new boolean[]{fatherNonBiological, motherNonBiological}: null);
	}

	/**
	 * Returns whether the child at position {@code idx} is a biological
	 * child of the couple that owns this panel.
	 * <p>
	 * The relationship type is read from {@link SiblingsData} (per-couple),
	 * not from {@link IndividualSummary} (per-individual flyweight), because the
	 * same individual can be a biological child in one couple and an adopted
	 * child in another.
	 */
	private boolean isBiologicalChild(final int idx){
		if(data == null)
			return true;

		final List<IndividualSummary> siblings = data.getSiblings();
		if(idx >= siblings.size())
			return false;

		final IndividualSummary child = siblings.get(idx);
		final String relType = data.getRelationshipType(child.getId());
		return RelationshipReader.isTypeBiologicalChild(relType);
	}

	private void pointTest(final Graphics2D g2){
		final Point[] enterPoints = getPaintingEnterPoints();
		for(final Point enterPoint : enterPoints)
			GUIHelper.drawX(g2, enterPoint);
	}


	public SiblingsPanel withListener(final IndividualListener listener,
			final EntityPopupMenuFactory<IndividualPanel, IndividualListener> popupMenuFactory){
		this.listener = listener;
		this.popupMenuFactory = popupMenuFactory;

		for(final IndividualPanel siblingBox : siblingBoxes)
			siblingBox.withListener(listener, popupMenuFactory);

		return this;
	}

	/**
	 * Populates the panel with siblings data. Ensures at least one placeholder box exists.
	 * <p>
	 * The siblings are displayed in the order of {@link SiblingsData#getSiblings()}, which is chronological (by preferred birth,
	 * whatever the relationship type; the children without a known birth last). That order is computed at render time from the
	 * evidence and is not genealogical data: it is never written to the model.
	 *
	 * @param data	Data containing the list of siblings/children.
	 */
	public SiblingsPanel withSiblingsData(final SiblingsData data){
		this.data = data;

		updateData();

		return this;
	}

	private void updateData(){
		removeAll();
		siblingBoxes.clear();

		if(data != null){
			final List<IndividualSummary> siblings = data.getSiblings();
			for(int i = 0, siblingsCount = siblings.size(); i < siblingsCount; i ++){
				final IndividualSummary siblingData = siblings.get(i);

				final String siblingId = siblingData.getId();
				final boolean hasDescendants = data.hasDescendants(siblingId);

				final JPanel boxContainer = createSiblingContainer(hasDescendants);
				final IndividualPanel siblingBox = IndividualPanel.create(boxType, model)
					.withListener(listener, popupMenuFactory)
					.withParent(father, mother)
					.withDisableAddChild()
					.withIndividualData(siblingData);
				boxContainer.add(siblingBox);
				final String constraint = (showPartner || i < siblingsCount - 1
					? (treeLayout == TreeLayout.VERTICAL? "gapbottom " + SIBLING_SEPARATION: "gapright " + SIBLING_SEPARATION)
					: StringUtils.EMPTY);
				add(boxContainer, constraint);
				siblingBoxes.add(siblingBox);
			}
		}

//		if(data == null || !data.isOnlyRoot()){
//			// Add empty placeholder box for adding a new sibling
//			final JPanel emptyBoxContainer = createSiblingContainer(false);
//			final IndividualPanel emptySiblingBox = IndividualPanel.create(boxType, model)
//				.withListener(listener)
//				.withParent(father, mother);
//			emptyBoxContainer.add(emptySiblingBox);
//			add(emptyBoxContainer);
//			siblingBoxes.add(emptySiblingBox);
//		}

		revalidate();
		repaint();
	}

	private JPanel createSiblingContainer(final boolean hasDescendants){
		final JPanel container = new JPanel(new MigLayout("flowy,ins 0",
			"[grow,right]", "[]" + ConnectionStrokes.NAVIGATION_ARROW_SEPARATION + "[]"));
		container.setOpaque(false);

		final JLabel descendantsLabel = new JLabel();
		descendantsLabel.setPreferredSize(TreeIcons.ARROW_SIZE);
		if(hasDescendants)
			descendantsLabel.setIcon(TreeIcons.descendants(treeLayout));
		container.add(descendantsLabel);
		return container;
	}

	public List<IndividualPanel> getSiblingBoxes(){
		return siblingBoxes;
	}

	public Point[] getPaintingEnterPoints(){
		final int count = getComponentCount();
		final Point[] enterPoints = new Point[count];
		if(treeLayout == TreeLayout.VERTICAL)
			for(int i = 0; i < count; i ++){
				final Component comp = getComponent(i);
				final Point p = new Point(comp.getWidth() / 2, TreeIcons.ARROW_HEIGHT - 1);
				enterPoints[i] = SwingUtilities.convertPoint(comp, p, this);
			}
		else
			for(int i = 0; i < count; i ++){
				final Container container = (Container)getComponent(i);
				// extract individual panel
				final Component comp = container.getComponent(container.getComponentCount() - 1);

				final Point p = new Point(comp.getWidth() + TreeIcons.ARROW_HEIGHT - 1, (comp.getHeight() - 1) / 2);
				enterPoints[i] = SwingUtilities.convertPoint(comp, p, this);
			}
		return enterPoints;
	}


	public static void main(final String[] args) throws IOException{
		try{
			UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
		}
		catch(final Exception ignored){}

		final String modelUri = "/tests/TGMZ.flef";

		final String content;
		try(final InputStream is = SiblingsPanel.class.getResourceAsStream(modelUri)){
			content = new String(is.readAllBytes(), StandardCharsets.UTF_8);
		}

		final FLEFParser parser = new FLEFParser();
		final FLEFModel model = parser.parse(content);

		EventQueue.invokeLater(() -> {
			final SiblingsPanel panel = SiblingsPanel.create(null, null, BoxPanelType.SECONDARY, model,
				true, TreeLayout.VERTICAL);

			final JFrame frame = new JFrame();
			final Container contentPane = frame.getContentPane();
			contentPane.setLayout(new BorderLayout());
			contentPane.add(panel, BorderLayout.NORTH);
			frame.pack();
			frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
			frame.setLocationRelativeTo(null);
			frame.setVisible(true);
		});
	}

}
