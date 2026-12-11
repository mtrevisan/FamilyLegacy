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
package io.github.mtrevisan.familylegacy.exporter.gedcom;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


class GedcomExportTest{

	@Test
	void theAssociationWithAFamilyIsANoteThatNamesTheFamilyAndTheRole(){
		final String withRole = GedcomExport.familyAssociationNote("F12", "godfather");
		Assertions.assertTrue(withRole.contains("F12"), withRole);
		Assertions.assertTrue(withRole.endsWith(": godfather"), withRole);

		final String withoutRole = GedcomExport.familyAssociationNote("F12", null);
		Assertions.assertTrue(withoutRole.contains("F12"), withoutRole);
		Assertions.assertFalse(withoutRole.contains(":"), withoutRole);
	}

	@Test
	void aFileReferenceIsAPathInGedcom551(){
		Assertions.assertEquals("C:\\photos\\a b.jpg", GedcomExport.fileReference("C:\\photos\\a b.jpg", false));
		Assertions.assertEquals("", GedcomExport.fileReference("", false));
	}

	@Test
	void aFileReferenceIsAUriReferenceInGedcom7(){
		Assertions.assertEquals("file:///C:/photos/a%20b.jpg", GedcomExport.fileReference("C:\\photos\\a b.jpg", true));
		Assertions.assertEquals("photos/a%20b.jpg", GedcomExport.fileReference("photos\\a b.jpg", true));
		Assertions.assertEquals("photos/a.jpg", GedcomExport.fileReference("photos/a.jpg", true));
		Assertions.assertEquals("http://example.org/a.jpg", GedcomExport.fileReference("http://example.org/a.jpg", true));
		Assertions.assertEquals("", GedcomExport.fileReference("", true));
	}

}
