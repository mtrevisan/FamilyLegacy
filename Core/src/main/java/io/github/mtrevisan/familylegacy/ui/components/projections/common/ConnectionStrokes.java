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
package io.github.mtrevisan.familylegacy.ui.components.projections.common;

import io.github.mtrevisan.familylegacy.tree.ParentLink;

import java.awt.BasicStroke;
import java.awt.Stroke;


/** The strokes of the lines that connect the boxes of the family tree. */
public final class ConnectionStrokes{

	/** The length of a dot and of the gap after it (pixels). */
	public static final float DOT_LENGTH = 2.f;
	/** The length of a dash of an unknown link (pixels). */
	public static final float DASH_LENGTH = 6.f;
	/** The gap after a dash of an unknown link (pixels). */
	public static final float DASH_GAP = 3.f;
	/** The space between the arrows of navigation and the box they belong to (pixels). */
	public static final int NAVIGATION_ARROW_SEPARATION = 2;
	/** The line of a connection. */
	public static final Stroke CONNECTION_STROKE = new BasicStroke(1.f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL, 0.f);
	/** The dotted line of a connection that is not by birth (an adoption...). */
	public static final Stroke CONNECTION_STROKE_ADOPTED = new BasicStroke(1.f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL, 0.f,
		new float[]{DOT_LENGTH}, 0.f);
	/** The line of long dashes of a connection that is not known to be by birth or not (the generic child). */
	public static final Stroke CONNECTION_STROKE_UNKNOWN = new BasicStroke(1.f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL, 0.f,
		new float[]{DASH_LENGTH, DASH_GAP}, 0.f);


	private ConnectionStrokes(){}

	/** @return the stroke of a connection of that kind: solid, long dashes or dotted */
	public static Stroke of(final ParentLink link){
		return switch(link){
			case BIOLOGICAL -> CONNECTION_STROKE;
			case UNKNOWN -> CONNECTION_STROKE_UNKNOWN;
			case NON_BIOLOGICAL -> CONNECTION_STROKE_ADOPTED;
		};
	}

}
