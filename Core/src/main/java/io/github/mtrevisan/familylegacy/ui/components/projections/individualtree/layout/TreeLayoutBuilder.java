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
package io.github.mtrevisan.familylegacy.ui.components.projections.individualtree.layout;

import io.github.mtrevisan.familylegacy.individual.IndividualSummary;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.tree.GenealogyRepository;
import io.github.mtrevisan.familylegacy.tree.SiblingsData;
import io.github.mtrevisan.familylegacy.tree.Side;
import io.github.mtrevisan.familylegacy.tree.TreeNode;
import io.github.mtrevisan.familylegacy.ui.components.projections.common.BoxPanelType;
import io.github.mtrevisan.familylegacy.ui.components.projections.common.TreeLayout;
import io.github.mtrevisan.familylegacy.ui.components.projections.individual.EntityPopupMenuFactory;
import io.github.mtrevisan.familylegacy.ui.components.projections.individual.IndividualListener;
import io.github.mtrevisan.familylegacy.ui.components.projections.individual.IndividualPanel;
import io.github.mtrevisan.familylegacy.ui.components.projections.individual.PartnersPanel;
import io.github.mtrevisan.familylegacy.ui.components.projections.individual.SiblingsPanel;
import net.miginfocom.swing.MigLayout;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.JPanel;
import java.awt.Dimension;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;


/**
 * Utility class responsible for building the genealogical tree layout.
 * <p>
 * The layout reserves the columns that the ancestors need, from the root down to the configured maximum number of generations: a couple
 * takes as many columns as the couples above it (one if there is none), so that a branch that stops early leaves no hole, and a
 * family with few ancestors stays close together. Every cell is filled with a {@link PartnersPanel}: a real one when a
 * {@link TreeNode} exists, or a placeholder one when it does not.
 * <p>
 * The placeholder panels exist to guarantee that every generation row has
 * at least one panel of the same size as the real panels. Without them, a
 * row with no ancestors would collapse to zero height, shifting the root
 * individual upward. By filling every slot, the row height is always the
 * panel height and the root stays at the same vertical position
 * regardless of how many generations of ancestors are actually present in
 * the data.
 * <p>
 * The children slot (below the root in vertical layout, to the left in
 * horizontal layout) is intentionally left at its natural size: it does
 * not influence the position of the root individual and may legitimately
 * grow to fit its content (e.g. a large number of siblings).
 */
public final class TreeLayoutBuilder{

	private static final Logger LOGGER = LoggerFactory.getLogger(TreeLayoutBuilder.class);


	public static final int GENERATION_SEPARATOR_SIZE = 20;
	/** Canvas insets shared with the Sugiyama view, so both views have the same extents. */
	/** The vertical tree has no margin above and below, and a few pixels at the sides: the boxes at the ends of a wide row are not cut by the edge. */
	public static final String VERTICAL_INSETS = "0 10 0 10";
	public static final int HORIZONTAL_INSETS = 10;


	private TreeLayoutBuilder(){}


	/**
	 * Helper record to hold node layout metadata during BFS traversal.
	 *
	 * @param dimension	Column index if the genealogical tree is in horizontal, row otherwise.
	 */
	private record LayoutNodeItem(TreeNode node, int depth, int dimension, int span){}


	/**
	 * Builds the dynamic layout using cell placement.
	 * Each node represents a couple (individual + partner).
	 *
	 * @param mainPanel      the main layout panel
	 * @param rootNode       the root node of the tree
	 * @param showPartner    whether to show partner details
	 * @param maxAncestors   the maximum number of generations to display
	 * @param model          the FLEF model
	 * @param nodeToPanelMap map to store the node-to-panel association (will be populated)
	 * @param listener       the individual listener
	 * @param popupFactory   the popup menu factory
	 * @param treeLayout     the tree orientation layout
	 * @return a LayoutResult containing the children panel
	 */
	static SiblingsPanel buildLayout(final JPanel mainPanel, final TreeNode rootNode, final boolean showPartner,
			final int maxAncestors, final FLEFModel model, final GenealogyRepository genealogyRepository,
			final Map<TreeNode, PartnersPanel> nodeToPanelMap, final IndividualListener listener,
			final EntityPopupMenuFactory<IndividualPanel, IndividualListener> popupFactory, final TreeLayout treeLayout,
			final PartnerCycleHandler partnerCycleHandler){
		//the root shows a partner only if asked: the layout of the ancestors depends on it
		if(rootNode != null && !showPartner){
			final SiblingsData rootSiblingsData = SiblingsData.createSingleChild(rootNode.getIndividualData());
			rootNode.setPartnerAndBiologicalChildren(null, null, rootSiblingsData);
		}
		final int maxDepth = (rootNode != null? calculateSubtreeMaxDepth(rootNode, maxAncestors): 0);
		//the columns that the ancestors need: not the 2^maxDepth of a complete pedigree, that leaves a hole for each missing ancestor
		final Map<TreeNode, Integer> widths = new IdentityHashMap<>();
		final int maxLeafUnits = (rootNode != null? width(rootNode, 0, maxDepth, widths): 1);

		final boolean isVertical = (treeLayout == TreeLayout.VERTICAL);
		final String mainPanelConstraints = (isVertical? "ins " + VERTICAL_INSETS: "ins " + HORIZONTAL_INSETS);
		final String primaryConstraints = buildPrimaryConstraints(maxDepth);
		final String secondaryConstraints = buildSecondaryConstraints(maxLeafUnits);
		if(isVertical)
			mainPanel.setLayout(new MigLayout(mainPanelConstraints, secondaryConstraints, primaryConstraints));
		else
			mainPanel.setLayout(new MigLayout(mainPanelConstraints, primaryConstraints, secondaryConstraints));

		final List<Placement> placements = new ArrayList<>();
		final Deque<LayoutNodeItem> stack = new ArrayDeque<>();
		stack.push(new LayoutNodeItem(rootNode, 0, 0, maxLeafUnits));
		while(!stack.isEmpty()){
			final LayoutNodeItem item = stack.pop();

			final TreeNode node = item.node;
			final int depth = item.depth;
			final int dimension = item.dimension;
			final int span = item.span;

			if(node == null || hasNoDrawnParents(node, depth))
				continue;

			// Assign full span (maxLeafUnits) to root depth (depth 0) to keep parents centered,
			// otherwise use the calculated span for ancestor generations
			final String cellConstraints = cellConstraints(isVertical, depth, maxDepth, dimension, span, 0.5);
			if(LOGGER.isDebugEnabled())
				LOGGER.debug("{}+{}: {}", (node.getFather() != null? node.getFather().getIndividualId(): "null"),
					(node.getMother() != null? node.getMother().getIndividualId(): "null"), cellConstraints);

			// Create the panel for this slot
			final BoxPanelType boxPanelType = (depth == 0? BoxPanelType.PRIMARY: BoxPanelType.SECONDARY);
			final boolean isTopLayer = (depth == maxDepth);
			final boolean isRootCouple = (depth == 0);
			final PartnersPanel partnerPanel = createPanelForNode(node, boxPanelType, treeLayout, model,
				genealogyRepository, listener, popupFactory, isTopLayer, false, partnerCycleHandler,
				isRootCouple);

			nodeToPanelMap.put(node, partnerPanel);

			// Add the panel at the computed cell
			mainPanel.add(partnerPanel, cellConstraints);
			placements.add(new Placement(partnerPanel, node, depth, dimension, span));

			// Expand only existing parent nodes
			if(depth < maxDepth){
				final int nextDepth = depth + 1;
				final TreeNode motherNode = node.getMother();
				final TreeNode fatherNode = node.getFather();
				//each parent takes the columns its own ancestors need, the father on the left of the mother: a node that has only one
				//parent (a root without a partner) is centered on that parent
				final int fatherSpan = width(fatherNode, nextDepth, maxDepth, widths);
				final int motherSpan = width(motherNode, nextDepth, maxDepth, widths);

				// Push MOTHER first, then FATHER, so that FATHER is processed first (LIFO order)
				stack.push(new LayoutNodeItem(motherNode, nextDepth, dimension + fatherSpan, motherSpan));
				stack.push(new LayoutNodeItem(fatherNode, nextDepth, dimension, fatherSpan));
			}
		}

		alignBetweenBranches(mainPanel, placements, isVertical, maxDepth, widths);

		// Extract root parent records for the children panel
		final FLEFRecord father = (rootNode != null && rootNode.getFather() != null
			? rootNode.getFather().getIndividual()
			: null);
		final FLEFRecord mother = (rootNode != null && rootNode.getMother() != null
			? rootNode.getMother().getIndividual()
			: null);

		// Add the children panel at the end of the primary axis
		final SiblingsPanel childrenPanel = createChildrenPanel(father, mother, model, listener, popupFactory, rootNode,
			showPartner, treeLayout);
		//no nested scroll pane: the children live on the main canvas, which is the only scrolling/panning surface
		final String childrenCellConstraints = (isVertical
			? "cell 0 " + (maxDepth + 1) + ",span " + (maxLeafUnits + 2) + ",align center"
			: "cell 0 0,span 1 " + (maxLeafUnits + 2) + ",align center");
		mainPanel.add(childrenPanel, childrenCellConstraints);

		return childrenPanel;
	}

	/**
	 * @param node	A node of the tree ({@code null} takes no room).
	 * @param depth	The generation of the node (the root is 0).
	 * @param maxDepth	The last generation that is drawn.
	 * @param widths	What was already computed (filled by this call).
	 * @return	The columns the node takes: those of its two parents together, one if they are the last generation. A node (but the root)
	 * 	that has no parents shows an empty couple, that is not drawn: it takes no column, otherwise it would leave a hole that pushes the
	 * 	other branch away from its child.
	 */
	static int width(final TreeNode node, final int depth, final int maxDepth, final Map<TreeNode, Integer> widths){
		if(node == null || hasNoDrawnParents(node, depth))
			return 0;

		final Integer known = widths.get(node);
		if(known != null)
			return known;

		int width = 1;
		if(depth < maxDepth)
			width = Math.max(1, width(node.getFather(), depth + 1, maxDepth, widths) + width(node.getMother(), depth + 1, maxDepth, widths));
		widths.put(node, width);
		return width;
	}

	private record Placement(PartnersPanel panel, TreeNode node, int depth, int dimension, int span){}

	private static String cellConstraints(final boolean isVertical, final int depth, final int maxDepth, final int dimension,
			final int span, final double alignment){
		final String along = Math.round(1000. * alignment) / 10. + "%";
		return (isVertical
			? "cell " + (dimension + 1) + StringUtils.SPACE + (maxDepth - depth) + ",span " + span + " 1,alignx " + along + ",aligny center"
			: "cell " + (depth + 1) + StringUtils.SPACE + (dimension + 1) + ",span 1 " + span + ",alignx center,aligny " + along);
	}

	/**
	 * The panel of a node shows its father and its mother side by side, and the parents of each of them are drawn above, in the
	 * columns of their own branch. When the two branches take a different number of columns the middle of the span is not the middle
	 * of the two branches, so the panel would sit far from the narrower one: it is put at the middle of the centers of the two
	 * branches, so that both are off by the same (small) amount. The sizes are known only when the panels exist.
	 */
	private static void alignBetweenBranches(final JPanel mainPanel, final List<Placement> placements, final boolean isVertical,
			final int maxDepth, final Map<TreeNode, Integer> widths){
		if(!(mainPanel.getLayout() instanceof MigLayout layout))
			return;

		//the columns are all as wide as the widest panel that takes one (size group)
		double column = 0.;
		for(final Placement placement : placements)
			if(placement.span == 1){
				final Dimension size = placement.panel.getPreferredSize();
				column = Math.max(column, (isVertical? size.width: size.height));
			}
		if(column == 0.)
			return;

		final double gap = PartnersPanel.GROUP_SEPARATION;
		for(final Placement placement : placements){
			final int depth = placement.depth;
			//the root stays in the middle: its children are centered under it, and moving it would widen the tree by twice the shift
			if(depth == 0 || depth >= maxDepth)
				continue;

			final int fatherSpan = width(placement.node.getFather(), depth + 1, maxDepth, widths);
			final int motherSpan = width(placement.node.getMother(), depth + 1, maxDepth, widths);
			if(fatherSpan == 0 || motherSpan == 0 || fatherSpan == motherSpan)
				continue;

			final Dimension size = placement.panel.getPreferredSize();
			final double panel = (isVertical? size.width: size.height);
			final double spanSize = (fatherSpan + motherSpan) * column + (fatherSpan + motherSpan - 1) * gap;
			if(spanSize <= panel)
				continue;

			final double fatherCenter = (fatherSpan * column + (fatherSpan - 1) * gap) / 2.;
			final double motherCenter = fatherSpan * (column + gap) + (motherSpan * column + (motherSpan - 1) * gap) / 2.;
			final double alignment = ((fatherCenter + motherCenter) / 2. - panel / 2.) / (spanSize - panel);
			final double clamped = Math.max(0., Math.min(1., alignment));
			layout.setComponentConstraints(placement.panel, cellConstraints(isVertical, depth, maxDepth, placement.dimension,
				placement.span, clamped));
		}
	}

	/** A node that is not the root and has no parents would show an empty couple: nothing is drawn for it. */
	private static boolean hasNoDrawnParents(final TreeNode node, final int depth){
		return (depth > 0 && node.getFather() == null && node.getMother() == null);
	}

	/**
	 * Calculates the maximum actual depth of the subtree up to {@code maxAncestors}.
	 *
	 * @param rootNode     the root node of the subtree
	 * @param maxAncestors the maximum configured generations
	 * @return actual maximum depth present in the subtree (0 if only root exists)
	 */
	private static int calculateSubtreeMaxDepth(final TreeNode rootNode, final int maxAncestors){
		if(rootNode == null)
			return 0;

		final Deque<TreeNode> stack = new ArrayDeque<>();
		final Map<TreeNode, Integer> depthMap = new HashMap<>();

		stack.push(rootNode);
		depthMap.put(rootNode, 0);

		int maxDepth = 0;

		while(!stack.isEmpty()){
			final TreeNode current = stack.pop();
			final int currentDepth = depthMap.get(current);

			//a node without parents shows an empty couple: a row of only those would be an empty gap above the tree
			if(currentDepth > maxDepth && (current.getFather() != null || current.getMother() != null))
				maxDepth = currentDepth;

			if(currentDepth < maxAncestors){
				final TreeNode father = current.getFather();
				if(father != null){
					stack.push(father);
					depthMap.put(father, currentDepth + 1);
				}

				final TreeNode mother = current.getMother();
				if(mother != null){
					stack.push(mother);
					depthMap.put(mother, currentDepth + 1);
				}
			}
		}

		return maxDepth;
	}

	/**
	 * Builds the constraint string for the primary axis (generation axis):
	 * rows in vertical layout, columns in horizontal layout.
	 * <p>
	 * Every ancestor slot uses the plain {@code []} constraint (natural
	 * size), because every cell is guaranteed to contain a panel. The
	 * row height is therefore always equal to the panel height, and the
	 * root stays at the same vertical position regardless of how many
	 * generations of ancestors are present.
	 * <p>
	 * The children slot is also natural: it does not influence the
	 * position of the root and may legitimately grow to fit its content.
	 *
	 * @param maxDepth the maximum ancestor depth (0 = root only)
	 * @return the constraint string
	 */
	private static String buildPrimaryConstraints(final int maxDepth){
		final StringBuilder constraints = new StringBuilder();
		for(int i = 0; i <= maxDepth; i ++){
			if(i > 0)
				constraints.append(GENERATION_SEPARATOR_SIZE);
			constraints.append("[]");
		}

		// Append children row constraint without trailing separator
		constraints.append(GENERATION_SEPARATOR_SIZE)
			.append("[]");
		return constraints.toString();
	}

	/**
	 * Builds secondary constraints ensuring uniform column/row sizes using Size Groups (sg col).
	 *
	 * @param totalLeafUnits the total number of allocated leaf units
	 * @return the secondary constraints string
	 */
	private static String buildSecondaryConstraints(final int totalLeafUnits){
		//the columns of the ancestors do not grow: a wide slot below (the children) widens only the two equal fillers at the sides, so
		//the position of the ancestors, relative to the root, does not depend on the size of anything else
		final StringBuilder constraints = new StringBuilder("[grow,sg pad]0");
		for(int i = 0; i < totalLeafUnits; i ++){
			if(i > 0)
				constraints.append(PartnersPanel.GROUP_SEPARATION);
			constraints.append("[center,sg col]");
		}
		constraints.append("0[grow,sg pad]");
		return constraints.toString();
	}

	public static PartnersPanel createPanelForNode(final TreeNode node, final BoxPanelType type,
			final TreeLayout treeLayout, final FLEFModel model, final GenealogyRepository genealogyRepository,
			final IndividualListener listener,
			final EntityPopupMenuFactory<IndividualPanel, IndividualListener> popupFactory,
			final boolean isTopLayer, final boolean suppressCollapseBadge,
			final PartnerCycleHandler partnerCycleHandler, final boolean isRootCouple){
		final PartnersPanel panel = PartnersPanel.create(type, treeLayout, model, genealogyRepository)
			.withListener(listener, popupFactory)
			.withShowAncestors(isTopLayer)
			.withSuppressCollapseBadge(suppressCollapseBadge)
			.withPartnerCycleEnabled(isRootCouple);
		if(partnerCycleHandler != null && isRootCouple && node != null)
			panel.withPartnerCycleListener((side, newPartner) -> {
				final TreeNode anchorNode = (side == Side.LEFT? node.getFather(): node.getMother());
				if(anchorNode != null)
					partnerCycleHandler.onPartnerCycled(anchorNode, side, newPartner);
			});

		if(node != null){
			final TreeNode father = node.getFather();
			final TreeNode mother = node.getMother();
			final TreeNode fatherFather = (father != null? father.getFather(): null);
			final TreeNode fatherMother = (father != null? father.getMother(): null);
			final TreeNode motherFather = (mother != null? mother.getFather(): null);
			final TreeNode motherMother = (mother != null? mother.getMother(): null);

			panel.getFatherPanel()
				.withParent(
					(fatherFather != null? fatherFather.getIndividual(): null),
					(fatherMother != null? fatherMother.getIndividual(): null));
			panel.getMotherPanel()
				.withParent(
					(motherFather != null? motherFather.getIndividual(): null),
					(motherMother != null? motherMother.getIndividual(): null));

			final IndividualSummary fatherData = (father != null? father.getIndividualData(): null);
			final IndividualSummary motherData = (mother != null? mother.getIndividualData(): null);
			panel.withBiologicalParents(fatherData, motherData);
		}

		return panel;
	}

	private static SiblingsPanel createChildrenPanel(final FLEFRecord father, final FLEFRecord mother,
			final FLEFModel model, final IndividualListener listener,
			final EntityPopupMenuFactory<IndividualPanel, IndividualListener> popupFactory, final TreeNode rootNode,
			final boolean showPartner, final TreeLayout treeLayout){
		final SiblingsPanel panel = SiblingsPanel.create(father, mother, BoxPanelType.SECONDARY, model, showPartner,
				treeLayout)
			.withListener(listener, popupFactory);
		if(rootNode != null)
			panel.withSiblingsData(rootNode.getBiologicalChildrenData());
		return panel;
	}

}
