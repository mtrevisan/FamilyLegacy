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
package io.github.mtrevisan.familylegacy.ui.components.projections.chronomap;

import org.jxmapviewer.viewer.Tile;

import javax.swing.SwingUtilities;
import java.awt.Component;
import java.util.Set;


/** Repaints a component when a tile that was still on its way gets loaded. */
final class TileRepaint{

	private TileRepaint(){}


	/**
	 * Registers (once per tile, as far as {@code listenedTiles} remembers it) a listener that repaints the component as soon as
	 * the tile is loaded.
	 *
	 * @param listenedTiles	The tiles already listened to.
	 * @param tile	The tile not loaded yet.
	 * @param target	The component to repaint.
	 */
	static void repaintWhenLoaded(final Set<Tile> listenedTiles, final Tile tile, final Component target){
		if(listenedTiles.add(tile))
			tile.addPropertyChangeListener("loaded", evt -> {
				listenedTiles.remove(tile);

				if(Boolean.TRUE.equals(evt.getNewValue()))
					SwingUtilities.invokeLater(target::repaint);
			});
	}

}
