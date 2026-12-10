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
package io.github.mtrevisan.familylegacy.ui.tools.consanguinity;

import io.github.mtrevisan.familylegacy.importer.gedcom.GEDCOMNode;
import io.github.mtrevisan.familylegacy.importer.gedcom.GEDCOMParser;
import io.github.mtrevisan.familylegacy.importer.gedcom.converters.GEDCOMToFLEFConverter;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;

import java.io.IOException;
import java.io.StringReader;
import java.util.List;


/** The file that the tests of the consanguinity share: a married couple of first cousins, with a child. */
public final class CousinMarriage{

	//Xavier and Yvonne are first cousins (grandchildren of Gino and Gina), married, with a child (Zeno)
	private static final String GEDCOM = """
		0 HEAD
		1 CHAR UTF-8
		0 @I1@ INDI
		1 NAME Gino /Rossi/
		1 SEX M
		0 @I2@ INDI
		1 NAME Gina /Bianchi/
		1 SEX F
		0 @I3@ INDI
		1 NAME Aldo /Rossi/
		1 SEX M
		0 @I4@ INDI
		1 NAME Berta /Rossi/
		1 SEX F
		0 @I5@ INDI
		1 NAME Wanda /Verdi/
		1 SEX F
		0 @I6@ INDI
		1 NAME Walter /Neri/
		1 SEX M
		0 @I7@ INDI
		1 NAME Xavier /Rossi/
		1 SEX M
		0 @I8@ INDI
		1 NAME Yvonne /Neri/
		1 SEX F
		0 @I9@ INDI
		1 NAME Zeno /Rossi/
		1 SEX M
		0 @F1@ FAM
		1 HUSB @I1@
		1 WIFE @I2@
		1 CHIL @I3@
		1 CHIL @I4@
		0 @F2@ FAM
		1 HUSB @I3@
		1 WIFE @I5@
		1 CHIL @I7@
		0 @F3@ FAM
		1 HUSB @I6@
		1 WIFE @I4@
		1 CHIL @I8@
		0 @F4@ FAM
		1 HUSB @I7@
		1 WIFE @I8@
		1 CHIL @I9@
		1 MARR
		2 DATE 1 JAN 1900
		""";


	private CousinMarriage(){}


	public static FLEFModel model() throws IOException{
		final List<GEDCOMNode> roots = new GEDCOMParser().parse(new StringReader(GEDCOM));
		return new GEDCOMToFLEFConverter().convert(roots);
	}

}
