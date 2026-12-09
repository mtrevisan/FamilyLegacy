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
package io.github.mtrevisan.familylegacy.quickentry;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


class HouseholdRelationTest{

	@Test
	void theWordsOfADocumentAreReadAsAKindOfRelation(){
		Assertions.assertEquals(HouseholdRelation.HEAD, HouseholdRelation.of("Head"));
		Assertions.assertEquals(HouseholdRelation.HEAD, HouseholdRelation.of("  householder "));
		Assertions.assertEquals(HouseholdRelation.SPOUSE, HouseholdRelation.of("WIFE"));
		Assertions.assertEquals(HouseholdRelation.SPOUSE, HouseholdRelation.of("Spouse"));
		Assertions.assertEquals(HouseholdRelation.CHILD, HouseholdRelation.of("son"));
		Assertions.assertEquals(HouseholdRelation.CHILD, HouseholdRelation.of("Daughter"));
		Assertions.assertEquals(HouseholdRelation.PARENT, HouseholdRelation.of("mother"));
	}

	@Test
	void anyOtherWordIsOtherAndNothingIsNull(){
		Assertions.assertEquals(HouseholdRelation.OTHER, HouseholdRelation.of("servant"));
		Assertions.assertEquals(HouseholdRelation.OTHER, HouseholdRelation.of("boarder"));
		Assertions.assertNull(HouseholdRelation.of(null));
		Assertions.assertNull(HouseholdRelation.of("   "));
	}

	@Test
	void everyOfferedKindIsReadBackFromItsLabel(){
		for(final HouseholdRelation relation : HouseholdRelation.offered()){
			Assertions.assertFalse(relation.label().isBlank());
			Assertions.assertEquals(relation, HouseholdRelation.of(relation.label()));
		}
	}

	@Test
	void theKindsSayWhichRelationshipLinksThemToTheHead(){
		Assertions.assertEquals("spouse", HouseholdRelation.SPOUSE.relationshipType());
		Assertions.assertTrue(HouseholdRelation.SPOUSE.headIsSubject());
		Assertions.assertEquals("child", HouseholdRelation.CHILD.relationshipType());
		Assertions.assertFalse(HouseholdRelation.CHILD.headIsSubject());
		Assertions.assertTrue(HouseholdRelation.PARENT.headIsSubject());
		Assertions.assertNull(HouseholdRelation.HEAD.relationshipType());
		Assertions.assertNull(HouseholdRelation.OTHER.relationshipType());
	}

}
