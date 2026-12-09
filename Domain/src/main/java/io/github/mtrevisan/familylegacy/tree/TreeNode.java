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
package io.github.mtrevisan.familylegacy.tree;

import io.github.mtrevisan.familylegacy.individual.IndividualSummary;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;


/**
 * Represents a single node within the biological ancestor tree.
 */
public final class TreeNode{

	private FLEFRecord individual;
	private IndividualSummary individualData;

	private TreeNode father;
	private TreeNode mother;
	/** How the father is linked to this individual (by birth, unknown, adoptive, foster, guardian, step...). */
	private ParentLink fatherLink = ParentLink.BIOLOGICAL;
	/** How the mother is linked to this individual (by birth, unknown, adoptive, foster, guardian, step...). */
	private ParentLink motherLink = ParentLink.BIOLOGICAL;

	private FLEFRecord partner;
	private IndividualSummary partnerData;

	// biological children of the individual
	private SiblingsData biologicalChildrenData;

	// -1 = children, 0 = target, 1 = parents, 2 = grandparents...
	private final int generation;


	public TreeNode(final SiblingsData biologicalChildrenData){
		this.biologicalChildrenData = biologicalChildrenData;

		generation = -1;
	}

	public TreeNode(final FLEFRecord individual, final IndividualSummary individualData, final int generation){
		this.individual = individual;
		this.individualData = individualData;

		this.generation = generation;
	}


	public FLEFRecord getIndividual(){
		return individual;
	}

	public IndividualSummary getIndividualData(){
		return individualData;
	}

	public String getIndividualId(){
		if(individual != null)
			return individual.getId();

		return (individualData != null? individualData.getId(): null);
	}

	public String getPartnerId(){
		if(partner != null)
			return partner.getId();

		return (partnerData != null? partnerData.getId(): null);
	}

	public TreeNode getFather(){
		return father;
	}

	public void setFather(final TreeNode treeNode){
		father = treeNode;
	}

	public TreeNode getMother(){
		return mother;
	}

	public void setMother(final TreeNode treeNode){
		mother = treeNode;
	}

	public ParentLink getFatherLink(){
		return fatherLink;
	}

	public ParentLink getMotherLink(){
		return motherLink;
	}

	public boolean isFatherNonBiological(){
		return (fatherLink == ParentLink.NON_BIOLOGICAL);
	}

	public boolean isMotherNonBiological(){
		return (motherLink == ParentLink.NON_BIOLOGICAL);
	}

	public void setParentLinks(final ParentLink fatherLink, final ParentLink motherLink){
		this.fatherLink = fatherLink;
		this.motherLink = motherLink;
	}

	public FLEFRecord getPartner(){
		return partner;
	}

	public IndividualSummary getPartnerData(){
		return partnerData;
	}

	public SiblingsData getBiologicalChildrenData(){
		return biologicalChildrenData;
	}

	public void setPartnerAndBiologicalChildren(final FLEFRecord partner, final IndividualSummary partnerData,
			final SiblingsData biologicalChildrenData){
		this.partner = partner;
		this.partnerData = partnerData;
		this.biologicalChildrenData = biologicalChildrenData;
	}

	public int getGeneration(){
		return generation;
	}

}
