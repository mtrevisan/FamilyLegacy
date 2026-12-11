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
package io.github.mtrevisan.familylegacy.exporter.gramps;

import io.github.mtrevisan.familylegacy.exporter.ExportOptions;
import io.github.mtrevisan.familylegacy.exporter.ExportScope;
import io.github.mtrevisan.familylegacy.exporter.SourceLevel;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.privacy.PrivacyPolicy;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.GZIPInputStream;


/** The crop of an image is written as a region in whole percentages; a relative file is looked for in the directory of the project. */
class GrampsExportRegionTest{

	private static final String AUDIT = "\taudit.creation.date 2020-01-01T00:00:00Z\n";

	@TempDir
	Path directory;


	private static String flef(final String uri, final int x, final int y, final int width, final int height){
		return "media M1 {\n\turi " + uri + "\n\tkind image\n" + AUDIT + "}\n"
			+ "individual I1 {\n\tname.part.type given\n\tname.part.value Mario\n"
			+ "\tmedia {\n\t\tmedia M1\n\t\tcrop {\n\t\t\tx " + x + "\n\t\t\ty " + y + "\n\t\t\twidth " + width + "\n\t\t\theight " + height + "\n\t\t}\n\t}\n"
			+ AUDIT + "}\n";
	}

	private void image(final String name, final int width, final int height) throws IOException{
		ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "png", directory.resolve(name).toFile());
	}

	private String export(final String flef, final Path projectDirectory) throws IOException{
		final FLEFModel model = new FLEFParser().parse(flef);
		final Path target = directory.resolve("out.gramps");
		final ExportOptions options = new ExportOptions(ExportScope.WHOLE_TREE, null, null, null, PrivacyPolicy.SHOW_ALL, true, SourceLevel.FULL,
			projectDirectory);
		new GrampsFileExporter().export(model, target, options, (percent, text) -> {});
		try(final InputStream in = new GZIPInputStream(Files.newInputStream(target))){
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}


	@Test
	void aCropIsWrittenAsAWholePercentageRegionInsideTheObjref() throws IOException{
		image("photo.png", 200, 100);

		//x 20..60 of 200 is 10..30 %, y 10..60 of 100 is 10..60 %
		final String xml = export(flef("photo.png", 20, 10, 40, 50), directory);

		Assertions.assertTrue(xml.contains("<objref hlink=\"_o1\"><region corner1_x=\"10\" corner1_y=\"10\" corner2_x=\"30\" corner2_y=\"60\"/></objref>"),
			xml);
		//the objref of a person comes after its gender (and its events) in the order of the DTD
		Assertions.assertTrue(xml.indexOf("</gender>") < xml.indexOf("<objref"), xml);
	}

	@Test
	void aCropOutsideTheImageIsClampedToTheImage() throws IOException{
		image("photo.png", 100, 100);

		final String xml = export(flef("photo.png", 50, 50, 500, 500), directory);

		Assertions.assertTrue(xml.contains("<region corner1_x=\"50\" corner1_y=\"50\" corner2_x=\"100\" corner2_y=\"100\"/>"), xml);
	}

	@Test
	void aRelativeFileIsNotFoundWithoutTheDirectoryOfTheProject() throws IOException{
		image("photo.png", 200, 100);

		final String xml = export(flef("photo.png", 20, 10, 40, 50), null);

		//the size of the image is unknown: the media is referenced with no region
		Assertions.assertTrue(xml.contains("<objref hlink=\"_o1\"></objref>"), xml);
		Assertions.assertFalse(xml.contains("<region"), xml);
	}

	@Test
	void aFileThatIsNotAnImageGivesNoRegion() throws IOException{
		Files.writeString(directory.resolve("photo.png"), "not an image", StandardCharsets.UTF_8);

		final String xml = export(flef("photo.png", 20, 10, 40, 50), directory);

		Assertions.assertFalse(xml.contains("<region"), xml);
	}

	@Test
	void aRelativeNameIsResolvedAgainstTheDirectoryAndAnAbsoluteOneIsKept(){
		final Path absolute = directory.resolve("a.png").toAbsolutePath();

		Assertions.assertEquals(directory.resolve("a.png"), GrampsExport.resolveFile("a.png", directory));
		Assertions.assertEquals(absolute, GrampsExport.resolveFile(absolute.toString(), directory));
		Assertions.assertEquals(Path.of("a.png"), GrampsExport.resolveFile("a.png", null));
	}

}
