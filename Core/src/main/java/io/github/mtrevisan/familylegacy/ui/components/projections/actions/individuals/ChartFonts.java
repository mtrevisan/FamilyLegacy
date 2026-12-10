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
package io.github.mtrevisan.familylegacy.ui.components.projections.actions.individuals;

import io.github.mtrevisan.familylegacy.util.PluginLoader;
import org.apache.fontbox.ttf.TrueTypeFont;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.FontMappers;
import org.apache.pdfbox.pdmodel.font.FontMapping;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;


/**
 * The fonts of one PDF document, embedded so that the file reads the same everywhere: Noto Sans (regular and italic) from the
 * {@code fonts} directory, or Arial of the system, or the standard Helvetica (Western characters only) when there is neither; the
 * characters those do not have (Greek and Cyrillic are in Noto Sans; Arabic, Hebrew, Thai, Indic, Chinese, Japanese, Korean are in the other
 * fonts of the directory) are written with the first other font that has them, loaded only when needed.
 * <p>
 * The text is not shaped: the letters of the scripts that join or reorder (Arabic, Indic) are the isolated forms.
 * </p>
 */
final class ChartFonts{

	/** A piece of text that one font writes. */
	record Run(PDFont font, String text){}


	private final PDDocument document;
	private final PDFont regular;
	private final PDFont italic;
	private final List<Path> others = new ArrayList<>();
	private boolean othersListed;
	private final Map<Path, PDFont> loaded = new HashMap<>();
	private final Map<Path, Boolean> unusable = new HashMap<>();


	/**
	 * @param document	The document the fonts are embedded in.
	 * @param family	The font the user chose ({@code null} for the automatic one: Noto Sans, Arial, Helvetica); the characters it does not
	 * 	have are written with the others.
	 */
	ChartFonts(final PDDocument document, final String family){
		this.document = document;
		final PDFont[] faces = faces(document, family);
		regular = faces[0];
		italic = faces[1];
	}


	private static PDFont[] faces(final PDDocument document, final String family){
		if(family != null && !family.isBlank())
			try{
				final FontMapping<TrueTypeFont> chosen = FontMappers.instance()
					.getTrueTypeFont(family, null);
				//(a fallback is another font than the one chosen: the automatic ones are better)
				if(chosen != null && chosen.getFont() != null && !chosen.isFallback()){
					final PDFont face = PDType0Font.load(document, chosen.getFont(), true);
					return new PDFont[]{face, face};
				}
			}
			catch(final IOException | RuntimeException ignored){
				//the automatic ones
			}
		try{
			final Path directory = PluginLoader.fontsDirectory();
			if(directory != null){
				final Path regular = directory.resolve("NotoSans-Regular.ttf");
				final Path italic = directory.resolve("NotoSans-Italic.ttf");
				if(Files.isRegularFile(regular))
					return new PDFont[]{PDType0Font.load(document, regular.toFile()),
						(Files.isRegularFile(italic)? PDType0Font.load(document, italic.toFile()): PDType0Font.load(document, regular.toFile()))};
			}
		}
		catch(final IOException | RuntimeException ignored){
			//the next ones
		}
		try{
			final File arial = new File(System.getenv().getOrDefault("WINDIR", "C:\\Windows") + "\\Fonts\\arial.ttf");
			final File arialItalic = new File(arial.getParentFile(), "ariali.ttf");
			if(arial.isFile())
				return new PDFont[]{PDType0Font.load(document, arial),
					(arialItalic.isFile()? PDType0Font.load(document, arialItalic): PDType0Font.load(document, arial))};
		}
		catch(final IOException | RuntimeException ignored){
			//the standard ones
		}
		return new PDFont[]{new PDType1Font(Standard14Fonts.FontName.HELVETICA), new PDType1Font(Standard14Fonts.FontName.HELVETICA_OBLIQUE)};
	}


	/** @return	The text as pieces, each in a font that has its characters (a question mark where no font has one). */
	List<Run> runs(final String text, final boolean isItalic){
		final PDFont primary = (isItalic? italic: regular);
		final List<Run> runs = new ArrayList<>(1);
		PDFont current = null;
		final StringBuilder piece = new StringBuilder();
		final String normalized = text.replace('\u2012', '\u2013');
		for(int i = 0; i < normalized.length(); ){
			final int codePoint = normalized.codePointAt(i);
			i += Character.charCount(codePoint);
			final String character = new String(Character.toChars(codePoint));
			PDFont font = fontFor(primary, character);
			String value = character;
			if(font == null){
				font = primary;
				value = (can(primary, "?")? "?": " ");
			}
			if(font != current && !piece.isEmpty()){
				runs.add(new Run(current, piece.toString()));
				piece.setLength(0);
			}
			current = font;
			piece.append(value);
		}
		if(!piece.isEmpty())
			runs.add(new Run(current, piece.toString()));
		return runs;
	}

	/** @return	The width of the text in the font, in thousandths of the size. */
	static float width(final List<Run> runs) throws IOException{
		float total = 0.f;
		for(final Run run : runs)
			total += run.font().getStringWidth(run.text());
		return total;
	}

	private PDFont fontFor(final PDFont primary, final String character){
		if(can(primary, character))
			return primary;

		if(!othersListed){
			othersListed = true;
			final Path directory = PluginLoader.fontsDirectory();
			if(directory != null && Files.isDirectory(directory))
				try(final Stream<Path> files = Files.list(directory)){
					files.filter(file -> file.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".ttf"))
						.filter(file -> !file.getFileName().toString().contains("Bold") && !file.getFileName().toString().contains("Italic"))
						.sorted()
						.forEach(others::add);
				}
				catch(final IOException | RuntimeException ignored){
					//no other fonts
				}
		}
		for(final Path path : others){
			if(unusable.containsKey(path))
				continue;

			PDFont font = loaded.get(path);
			if(font == null)
				try{
					font = PDType0Font.load(document, path.toFile());
					loaded.put(path, font);
				}
				catch(final IOException | RuntimeException e){
					unusable.put(path, Boolean.TRUE);
					continue;
				}
			if(can(font, character))
				return font;
		}
		return null;
	}

	private static boolean can(final PDFont font, final String character){
		try{
			font.encode(character);
			return true;
		}
		catch(final IOException | IllegalArgumentException | UnsupportedOperationException e){
			return false;
		}
	}

}
