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


/** The GEDCOM tags that the exporter writes more than once (shared by {@link GedcomWriter} and {@link GedcomExport}). */
final class GedcomTags{

	static final String HEAD = "HEAD";
	static final String GEDC = "GEDC";
	static final String VERS = "VERS";
	static final String FORM = "FORM";
	static final String CHAR = "CHAR";
	static final String SOUR = "SOUR";
	static final String NOTE = "NOTE";
	static final String INDI = "INDI";
	static final String FAM = "FAM";
	static final String TRLR = "TRLR";
	static final String SUBM = "SUBM";
	static final String REPO = "REPO";
	static final String OBJE = "OBJE";
	static final String ASSO = "ASSO";
	static final String RELA = "RELA";
	static final String DATE = "DATE";
	static final String TIME = "TIME";
	static final String TEXT = "TEXT";
	static final String PAGE = "PAGE";
	static final String DATA = "DATA";
	static final String TITL = "TITL";
	static final String FILE = "FILE";
	static final String NAME = "NAME";
	static final String CONT = "CONT";
	static final String CONC = "CONC";
	static final String TYPE = "TYPE";
	static final String ROLE = "ROLE";
	static final String EVEN = "EVEN";
	static final String PHRASE = "PHRASE";
	static final String OTHER = "OTHER";
	static final String WITN = "WITN";
	static final String RESI = "RESI";
	static final String RESN = "RESN";
	static final String NCHI = "NCHI";
	static final String MEDI = "MEDI";
	static final String MARR = "MARR";
	static final String ENGA = "ENGA";
	static final String FACT = "FACT";
	static final String QUAY = "QUAY";
	static final String MIME = "MIME";
	static final String AGE = "AGE";
	static final String PLAC = "PLAC";
	static final String SEX = "SEX";
	static final String HUSB = "HUSB";
	static final String WIFE = "WIFE";
	static final String CHIL = "CHIL";
	static final String FAMS = "FAMS";
	static final String FAMC = "FAMC";
	static final String PEDI = "PEDI";
	static final String CALN = "CALN";
	static final String AUTH = "AUTH";
	static final String PUBL = "PUBL";
	static final String SURN = "SURN";
	static final String GIVN = "GIVN";
	static final String NPFX = "NPFX";
	static final String NSFX = "NSFX";
	static final String NICK = "NICK";
	static final String SPFX = "SPFX";
	static final String CAUS = "CAUS";
	static final String WIDTH = "WIDTH";
	static final String HEIGHT = "HEIGHT";
	static final String LEFT = "LEFT";
	static final String TOP = "TOP";
	static final String CROP = "CROP";
	static final String MAP = "MAP";
	static final String LATI = "LATI";
	static final String LONG = "LONG";
	static final String WWW = "WWW";
	static final String FAX = "FAX";
	static final String EMAIL = "EMAIL";
	static final String PHON = "PHON";
	static final String ADDR = "ADDR";
	static final String COPR = "COPR";
	static final String REFN = "REFN";
	static final String CHAN = "CHAN";
	static final String CREA = "CREA";
	static final String RELI = "RELI";
	static final String ALIA = "ALIA";
	static final String OFFICIATOR = "OFFICIATOR";
	static final String CONFIDENTIAL = "CONFIDENTIAL";
	static final String SEX_MALE = "M";
	static final String SEX_FEMALE = "F";
	/** The value of QUAY for primary, secondary and any other assessed information. */
	static final String QUALITY_PRIMARY = "3";
	static final String QUALITY_SECONDARY = "2";
	static final String QUALITY_OTHER = "1";
	/** The values of the TYPE of a marriage. */
	static final String MARRIAGE_CIVIL = "civil";
	static final String MARRIAGE_RELIGIOUS = "religious";
	static final String CUSTOM_TYPE = "_TYPE";
	static final String CUSTOM_PUBLISHER = "_PUBL";
	static final String CUSTOM_PREFERRED = "_PREF";
	static final String CUSTOM_UNION_KIND = "_KIND";
	static final String CUSTOM_DATE = "_DATE";
	static final String CUSTOM_CUT = "_CUTD";
	static final String CUSTOM_CUT_FLAG = "_CUT";


	private GedcomTags(){}

}
