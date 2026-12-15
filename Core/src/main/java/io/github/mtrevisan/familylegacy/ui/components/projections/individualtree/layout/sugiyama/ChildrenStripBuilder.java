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
package io.github.mtrevisan.familylegacy.ui.components.projections.individualtree.layout.sugiyama;

import io.github.mtrevisan.familylegacy.individual.IndividualSummary;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.tree.TreeNode;
import io.github.mtrevisan.familylegacy.ui.components.projections.common.BoxPanelType;
import io.github.mtrevisan.familylegacy.ui.components.projections.common.TreeLayout;
import io.github.mtrevisan.familylegacy.ui.components.projections.individual.EntityPopupMenuFactory;
import io.github.mtrevisan.familylegacy.ui.components.projections.individual.IndividualListener;
import io.github.mtrevisan.familylegacy.ui.components.projections.individual.IndividualPanel;
import io.github.mtrevisan.familylegacy.ui.components.projections.individual.SiblingsPanel;
import io.github.mtrevisan.familylegacy.ui.components.projections.individualtree.layout.IndividualTreeGraphListener;

import java.util.List;


/**
 * Builds the bottom strip that shows the children of the root couple.
 */
final class ChildrenStripBuilder{

	private ChildrenStripBuilder(){}


	/**
	 * Builds the {@link SiblingsPanel} that shows the children of the root
	 * couple. The returned panel is always created, even when the root has
	 * no children: use {@link #hasChildren(TreeNode)} to decide whether to
	 * add it to the canvas.
	 */
	static SiblingsPanel build(final TreeNode rootNode, final FLEFModel model, final boolean showPartner,
			final TreeLayout treeLayout, final IndividualTreeGraphListener treeListener,
			final EntityPopupMenuFactory<IndividualPanel, IndividualListener> popupFactory){
		FLEFRecord father = extractParentBySex(rootNode, SexType.MALE);
		FLEFRecord mother = extractParentBySex(rootNode, SexType.FEMALE);
		//a parent whose sex is not known (common in imported files) takes the place that is free, so that the children are not shown under
		//one parent only
		if(rootNode != null)
			for(final IndividualSummary summary : new IndividualSummary[]{rootNode.getIndividualData(), rootNode.getPartnerData()})
				if(summary != null && summary.getIndividual() != null && summary.getSex() != SexType.MALE && summary.getSex() != SexType.FEMALE)
					if(father == null)
						father = summary.getIndividual();
					else if(mother == null)
						mother = summary.getIndividual();

		final BoxPanelType boxType = BoxPanelType.SECONDARY;
		final SiblingsPanel siblingsPanel = SiblingsPanel.create(father, mother, boxType, model, showPartner, treeLayout)
			.withListener(treeListener, popupFactory);

		if(rootNode != null)
			siblingsPanel.withSiblingsData(rootNode.getBiologicalChildrenData());

		return siblingsPanel;
	}

	static boolean hasChildren(final TreeNode rootNode){
		if(rootNode == null || rootNode.getBiologicalChildrenData() == null)
			return false;

		final List<IndividualSummary> children = rootNode.getBiologicalChildrenData()
			.getSiblings();
		return (children != null && !children.isEmpty());
	}


	/* ======================================================================
	 *                          Internal
	 * ====================================================================== */

	/**
	 * Extracts the parent record of the given sex from the root node,
	 * checking first the node's own individual data and then its partner.
	 * The partner takes precedence, matching the original behaviour.
	 */
	private static FLEFRecord extractParentBySex(final TreeNode rootNode, final SexType sex){
		if(rootNode == null)
			return null;

		FLEFRecord result = null;
		final IndividualSummary individualData = rootNode.getIndividualData();
		if(individualData != null && individualData.getSex() == sex)
			result = individualData.getIndividual();
		final IndividualSummary partnerData = rootNode.getPartnerData();
		if(partnerData != null && partnerData.getSex() == sex)
			result = partnerData.getIndividual();
		return result;
	}

}
