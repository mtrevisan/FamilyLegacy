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
package io.github.mtrevisan.familylegacy.ui.components;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.preferences.MediaPathDisplay;
import io.github.mtrevisan.familylegacy.ui.helpers.CancellableTask;
import io.github.mtrevisan.familylegacy.ui.helpers.ResourceHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.TextRendering;
import io.github.mtrevisan.familylegacy.ui.helpers.ThemedColor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;


/**
 * A horizontal carousel panel that displays thumbnails of images asynchronously.
 * The thumbnails are loaded in the background to avoid blocking the UI.
 */
public class ImageCarouselPanel extends JPanel{

	private static final Logger LOGGER = LoggerFactory.getLogger(ImageCarouselPanel.class);

	private static final int THUMBNAIL_SIZE = 80;
	private static final int GAP = 4;

	private static final String CONSTRAINT_IMAGES = "images";
	private static final String CONSTRAINT_EMPTY = "empty";


	private final DefaultListModel<ThumbnailInfo> model = new DefaultListModel<>();

	private List<String> imageUris = new ArrayList<>();
	private final CancellableTask thumbnailTask = new CancellableTask();
	/** What to do with the URI of a thumbnail that was double clicked ({@code null} for nothing). */
	private Consumer<String> openListener;


	public ImageCarouselPanel(){
		setLayout(new CardLayout());
		setBorder(BorderFactory.createTitledBorder(I18N.t("dialog.media.images_carousel.title")));

		// Scroll pane with the list
		final JList<ThumbnailInfo> list = createList();

		final JScrollPane scrollPane = new JScrollPane(list);
		scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
		scrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER);
		scrollPane.setBorder(BorderFactory.createEmptyBorder());

		// Empty state label
		final JLabel emptyLabel = new JLabel(I18N.t("dialog.media.images_carousel.empty"), SwingConstants.CENTER);
		emptyLabel.setFont(emptyLabel.getFont().deriveFont(Font.ITALIC));
		emptyLabel.setForeground(ThemedColor.of(Color.GRAY));
		emptyLabel.setPreferredSize(new Dimension(0, 80));

		add(scrollPane, CONSTRAINT_IMAGES);
		add(emptyLabel, CONSTRAINT_EMPTY);

		// Start with empty state
		showEmpty(true);
	}

	private JList<ThumbnailInfo> createList(){
		final JList<ThumbnailInfo> list = new JList<>(model);
		list.setLayoutOrientation(JList.HORIZONTAL_WRAP);
		list.setVisibleRowCount(1);
		list.setCellRenderer(new ThumbnailCellRenderer());
		list.setFixedCellWidth(THUMBNAIL_SIZE + GAP);
		list.setFixedCellHeight(THUMBNAIL_SIZE + GAP);
		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

		//a double click on a thumbnail opens the image at full size
		list.addMouseListener(new MouseAdapter(){
			@Override
			public void mouseClicked(final MouseEvent evt){
				final Consumer<String> listener = openListener;
				if(listener == null || evt.getClickCount() != 2 || !SwingUtilities.isLeftMouseButton(evt))
					return;

				final int index = list.locationToIndex(evt.getPoint());
				final Rectangle cell = (index >= 0? list.getCellBounds(index, index): null);
				if(cell != null && cell.contains(evt.getPoint()))
					listener.accept(model.get(index).uri());
			}
		});
		return list;
	}

	/** @param listener	What to do with the URI of the image that was double clicked ({@code null} for nothing). */
	public void setOpenListener(final Consumer<String> listener){
		openListener = listener;
	}

	@Override
	public void removeNotify(){
		thumbnailTask.cancel();

		super.removeNotify();
	}

	private void showEmpty(final boolean show){
		final CardLayout cl = (CardLayout)getLayout();
		cl.show(this, (show? CONSTRAINT_EMPTY: CONSTRAINT_IMAGES));
	}

	/**
	 * Sets the list of image URIs to display as thumbnails.
	 * The thumbnails are loaded asynchronously.
	 *
	 * @param uris the list of image URIs ({@code null} or empty means no images)
	 */
	public void setImageUris(final List<String> uris){
		imageUris = (uris != null)? uris: new ArrayList<>();
		model.clear();

		if(imageUris.isEmpty()){
			showEmpty(true);

			return;
		}
		showEmpty(false);

		// Add placeholder entries for each URI
		for(final String uri : imageUris)
			model.addElement(new ThumbnailInfo(uri, null));

		// Start background loading
		loadThumbnails();
	}

	private void loadThumbnails(){
		//the list of the images changed: the thumbnails of the previous one are not needed any more
		thumbnailTask.cancel();
		if(imageUris.isEmpty())
			return;

		final List<String> uris = List.copyOf(imageUris);
		final SwingWorker<Void, ThumbnailInfo> worker = new SwingWorker<>(){
			@Override
			protected Void doInBackground(){
				for(final String uri : uris){
					if(isCancelled())
						break;

					final ImageIcon thumb = loadThumbnail(uri);
					publish(new ThumbnailInfo(uri, thumb));
				}

				return null;
			}

			@Override
			protected void process(final List<ThumbnailInfo> chunks){
				if(isCancelled())
					return;

				//(the places of the images are looked up once for all the thumbnails that arrived, not scanned for each one)
				final Map<String, List<Integer>> indexes = new HashMap<>();
				for(int i = 0, size = model.size(); i < size; i ++)
					indexes.computeIfAbsent(model.get(i).uri, key -> new ArrayList<>())
						.add(i);
				for(final ThumbnailInfo info : chunks)
					for(final int i : indexes.getOrDefault(info.uri, List.of()))
						model.set(i, info);
			}

			@Override
			protected void done(){
				if(!isCancelled())
					repaint();
			}
		};
		thumbnailTask.start(worker);
	}

	private ImageIcon loadThumbnail(final String uri){
		try{
			final BufferedImage img = ResourceHelper.readBufferedImage(new File(uri));
			if(img == null)
				return createPlaceholderIcon(THUMBNAIL_SIZE);

			//a real (small) image: the one of Image#getScaledInstance keeps a reference to the full size one, for ever
			final int targetSize = THUMBNAIL_SIZE - 4;
			return new ImageIcon(ResourceHelper.resize(img, targetSize, targetSize, false));
		}
		catch(final Exception e){
			//(a damaged or unsupported image is shown as a placeholder, as a missing one is: the reason is in the log)
			LOGGER.debug("Cannot read the image {}", uri, e);
			return createPlaceholderIcon(THUMBNAIL_SIZE);
		}
	}

	private static ImageIcon createPlaceholderIcon(final int size){
		final BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g2 = img.createGraphics();
		TextRendering.applyGray(g2);
		g2.setColor(ThemedColor.of(Color.LIGHT_GRAY));
		g2.fillRect(0, 0, size, size);
		g2.setColor(ThemedColor.of(Color.DARK_GRAY));
		g2.setFont(g2.getFont().deriveFont(10.f));
		g2.drawString(I18N.t("dialog.preferred.image.no_image"), 10, size / 2);
		g2.dispose();
		return new ImageIcon(img);
	}

	private record ThumbnailInfo(String uri, ImageIcon icon){}

	private static class ThumbnailCellRenderer extends DefaultListCellRenderer{
		@Override
		public Component getListCellRendererComponent(final JList<?> list, final Object value, final int index,
				final boolean isSelected, final boolean cellHasFocus){
			final JLabel label = (JLabel)super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
			if(value instanceof ThumbnailInfo(String uri, ImageIcon icon)){
				label.setIcon(icon);
				label.setText(null);
				label.setHorizontalAlignment(SwingConstants.CENTER);
				label.setVerticalAlignment(SwingConstants.CENTER);
				label.setPreferredSize(new Dimension(THUMBNAIL_SIZE + GAP, THUMBNAIL_SIZE + GAP));
				label.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
				label.setToolTipText(MediaPathDisplay.display(uri));
			}
			return label;
		}
	}
}