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
package io.github.mtrevisan.familylegacy.imaging.opencv;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.GradientPaint;
import java.awt.RenderingHints;
import java.awt.Rectangle;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;
import java.util.ServiceLoader;


/** The native libraries and the model load, a picture with no face gives no box and a drawn face is found where it is. */
class FaceDetectorTest{

	@Test
	void pictureWithoutFacesGivesNoBox() throws IOException{
		final BufferedImage image = new BufferedImage(320, 240, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g2 = image.createGraphics();
		g2.setColor(Color.GRAY);
		g2.fillRect(0, 0, 320, 240);
		g2.dispose();

		Assertions.assertTrue(new FaceDetector().detectFaces(image).isEmpty());
	}

	@Test
	void drawnFaceIsFoundWhereItIs() throws IOException{
		final BufferedImage image = drawnFace();

		final List<Rectangle> faces = new FaceDetector().detectFaces(image);

		Assertions.assertEquals(1, faces.size(), faces.toString());
		//(the face is the ellipse that drawnFace() fills: the box must cover most of it, and not much more)
		final Rectangle drawn = new Rectangle(112, 90, 176, 230);
		final Rectangle common = drawn.intersection(faces.getFirst());
		final double intersection = (double)common.width * common.height;
		final double union = (double)drawn.width * drawn.height + (double)faces.getFirst().width * faces.getFirst().height - intersection;
		Assertions.assertTrue(intersection / union > 0.5, faces.getFirst() + " against " + drawn);
	}

	private static BufferedImage drawnFace(){
		final BufferedImage image = new BufferedImage(400, 480, BufferedImage.TYPE_INT_RGB);
		final Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setPaint(new GradientPaint(0, 0, new Color(170, 190, 210), 0, 480, new Color(120, 130, 150)));
		g.fillRect(0, 0, 400, 480);
		//shoulders
		g.setColor(new Color(60, 70, 110));
		g.fill(new Ellipse2D.Double(20, 360, 360, 260));
		//neck
		g.setColor(new Color(214, 160, 125));
		g.fill(new Rectangle2D.Double(165, 300, 70, 90));
		//hair
		g.setColor(new Color(50, 35, 25));
		g.fill(new Ellipse2D.Double(105, 55, 190, 200));
		//face
		g.setPaint(new GradientPaint(100, 100, new Color(232, 180, 145), 300, 300, new Color(205, 150, 115)));
		g.fill(new Ellipse2D.Double(112, 90, 176, 230));
		//ears
		g.setColor(new Color(215, 160, 125));
		g.fill(new Ellipse2D.Double(100, 180, 22, 50));
		g.fill(new Ellipse2D.Double(278, 180, 22, 50));
		//eyebrows
		g.setStroke(new BasicStroke(7, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.setColor(new Color(50, 35, 25));
		g.draw(new Line2D.Double(140, 172, 185, 166));
		g.draw(new Line2D.Double(215, 166, 260, 172));
		//eyes
		for(final double cx : new double[]{163, 237}){
			g.setColor(Color.WHITE);
			g.fill(new Ellipse2D.Double(cx - 20, 182, 40, 20));
			g.setColor(new Color(70, 45, 25));
			g.fill(new Ellipse2D.Double(cx - 9, 182, 18, 20));
			g.setColor(Color.BLACK);
			g.fill(new Ellipse2D.Double(cx - 4, 187, 8, 10));
			g.setColor(new Color(150, 100, 80));
			g.setStroke(new BasicStroke(2));
			g.draw(new Arc2D.Double(cx - 20, 180, 40, 24, 0, 180, Arc2D.OPEN));
		}
		//nose
		g.setColor(new Color(180, 125, 95));
		g.setStroke(new BasicStroke(4, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.draw(new Line2D.Double(200, 195, 190, 250));
		g.draw(new Line2D.Double(190, 250, 210, 252));
		g.fill(new Ellipse2D.Double(184, 248, 8, 6));
		g.fill(new Ellipse2D.Double(208, 248, 8, 6));
		//mouth
		g.setColor(new Color(170, 70, 70));
		g.fill(new Ellipse2D.Double(172, 275, 56, 16));
		g.setColor(new Color(120, 40, 40));
		g.setStroke(new BasicStroke(2));
		g.draw(new Line2D.Double(172, 283, 228, 283));
		g.dispose();
		return image;
	}

	@Test
	void isProvidedAsAService(){
		//(the service is the interface of the application; in this package FaceDetector is the implementation)
		final io.github.mtrevisan.familylegacy.imaging.FaceDetector detector = ServiceLoader
			.load(io.github.mtrevisan.familylegacy.imaging.FaceDetector.class)
			.findFirst()
			.orElseThrow();

		Assertions.assertEquals("opencv", detector.id());
	}

}
