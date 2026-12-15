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
package io.github.mtrevisan.familylegacy.ui.components.lists;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.CropReader;
import io.github.mtrevisan.familylegacy.io.model.readers.MediaReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.preferences.MediaPathDisplay;
import io.github.mtrevisan.familylegacy.ui.bindings.BindingsHelper;
import io.github.mtrevisan.familylegacy.ui.components.searches.service.RecordSelectionDialog;
import io.github.mtrevisan.familylegacy.ui.handlers.MediaHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import io.github.mtrevisan.familylegacy.ui.undo.ChangeStateHolder;
import net.miginfocom.swing.MigLayout;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;


/**
 * Panel for selecting and managing a preferred image associated with a record.
 * The image is referenced via a MediaRecord and can be cropped.
 * <p>
 * Structure:
 * <pre>
 * struct {
 *   media: Xref&lt;MediaRecord&gt;
 *   crop?: CropRect
 * }
 * </pre>
 */
public class PreferredImagePanel extends JPanel implements ChangeStateHolder{

	private static final Logger LOGGER = LoggerFactory.getLogger(PreferredImagePanel.class);

	public static final String TAG_MEDIA = CropReader.TAG_MEDIA;
	public static final String TAG_CROP = CropReader.TAG_CROP;


	/** The thumbnail is a portrait box. */
	private static final int MAX_WIDTH = 80;
	private static final int MAX_HEIGHT = 100;


	private final ImageCropDialog cropDialog;

	private final Window parent;

	private final String path;
	private final FLEFModel model;

	private final JButton imageButton;

	private String documentId;
	private Rectangle cropRect;
	/** What is shown while there is no image: the silhouette of the boxes of the tree, in a dashed frame. */
	private Icon placeholderIcon = createPlaceholderIcon(null);


	/**
	 * Constructs a PreferredImagePanel.
	 *
	 * @param parent	the parent dialog (for showing modal dialogs)
	 */
	public PreferredImagePanel(final String path, final Window parent, final FLEFModel model){
		this.parent = parent;

		this.path = path;
		this.model = model;

		this.imageButton = new JButton();

		cropDialog = ImageCropDialog.create(parent);


		initComponents();
	}


	/**
	 * Tells that the crop of the preferred image is a region as well (the image of an individual: the crop tags it in the image), and says it
	 * in the dialog where the crop is edited.
	 *
	 * @param cropIsRegion	Whether the crop also tags the individual in the image.
	 */
	public void setCropIsRegion(final boolean cropIsRegion){
		cropDialog.setHint(cropIsRegion? I18N.t("dialog.preferred.image.crop.region_hint"): null);
	}

	/**
	 * Sets the silhouette shown, in a dashed frame, while there is no image (the one of the boxes of the tree: the caller gives it, so
	 * that this package does not depend on the one of the tree).
	 *
	 * @param silhouette	The silhouette ({@code null}: only the frame).
	 */
	public void setPlaceholderSilhouette(final ImageIcon silhouette){
		final boolean empty = (imageButton.getIcon() == placeholderIcon);
		placeholderIcon = createPlaceholderIcon(silhouette);
		if(empty)
			imageButton.setIcon(placeholderIcon);
	}

	private void initComponents(){
		setLayout(new MigLayout("ins 0,fillx", "[grow,align center]"));

		imageButton.setPreferredSize(new Dimension(MAX_WIDTH + 6, MAX_HEIGHT + 6));
		imageButton.setIcon(placeholderIcon);
		GUIHelper.named(imageButton, I18N.t("dialog.preferred.image.image.tooltip"));

		BindingsHelper.installBehavior(imageButton,
			() -> {
				final Icon icon = imageButton.getIcon();
				return (icon != null && icon != placeholderIcon);
			},
			this::setNewItem, null,
			null, null,
			builder -> {
				builder.item(I18N.t("popupmenu.set"), this::setNewItem);
				builder.separator();
				builder.selectionSensitiveItem(I18N.t("popupmenu.edit.crop"), this::editCrop);
				builder.separator();
				builder.selectionSensitiveItem(I18N.t("popupmenu.remove"), this::removeItem);
			}
		);

		add(imageButton, "growx");
	}

	/**
	 * Loads the preferred image data from the given record.
	 *
	 * @param record	the record containing the PREFERRED_IMAGE child
	 */
	public void load(final FLEFRecord record){
		clearImage();

		if(record == null || record.isEmpty())
			return;

		final FLEFRecord preferredImage = FLEFRecordHelper.findChild(record, path);
		if(preferredImage == null)
			return;

		documentId = FLEFRecordHelper.getChildValue(preferredImage, TAG_MEDIA);
		final FLEFRecord crop = FLEFRecordHelper.findChild(preferredImage, TAG_CROP);
		if(crop != null)
			cropRect = CropReader.extractPreferredImageCrop(crop);

		updatePreferredImage();
	}

	/**
	 * Saves the preferred image data to the given record.
	 * If no image is selected, does nothing.
	 *
	 * @param record	the record to save into
	 */
	public void save(final FLEFRecord record){
		clearRecord(record);

		if(StringUtils.isNotEmpty(documentId)){
			final FLEFRecord preferredImage = FLEFRecordHelper.getOrCreateTargetNode(record, path);
			FLEFRecordHelper.updateChildValue(preferredImage, TAG_MEDIA, documentId);
			if(cropRect != null && !cropRect.isEmpty()){
				final FLEFRecord crop = FLEFRecordHelper.getOrCreateTargetNode(preferredImage, TAG_CROP);
				FLEFRecordHelper.updateChildValue(crop, CropReader.TAG_X, String.valueOf(cropRect.x));
				FLEFRecordHelper.updateChildValue(crop, CropReader.TAG_Y, String.valueOf(cropRect.y));
				FLEFRecordHelper.updateChildValue(crop, CropReader.TAG_WIDTH, String.valueOf(cropRect.width));
				FLEFRecordHelper.updateChildValue(crop, CropReader.TAG_HEIGHT, String.valueOf(cropRect.height));
			}
		}
	}

	@Override
	public Object changeState(){
		return Arrays.asList(documentId, (cropRect != null? new Rectangle(cropRect): null));
	}

	/**
	 * Clears all tags from the preferred image node before saving.
	 *
	 * @param record the FLEF record to clean
	 */
	private void clearRecord(final FLEFRecord record){
		final FLEFRecord preferredImage = FLEFRecordHelper.findChild(record, path);
		if(preferredImage != null)
			FLEFRecordHelper.removeChildren(preferredImage, TAG_MEDIA, TAG_CROP);
	}

	/**
	 * Returns whether an image is currently selected.
	 *
	 * @return {@code true} if an image is selected, {@code false} otherwise
	 */
	public boolean hasImage(){
		return StringUtils.isNotEmpty(documentId);
	}

	/**
	 * Edits the crop rectangle for the currently selected image.
	 */
	private void editCrop(){
		if(!hasImage()){
			setNewItem();

			return;
		}

		final FLEFRecord document = model.getRecordById(documentId);
		if(document == null)
			return;

		final String uri = MediaReader.extractUri(document);
		if(uri == null)
			return;

		try{
			cropDialog.loadData(uri, cropRect);
			cropDialog.setVisible(true);

			if(cropDialog.isSaved()){
				cropRect = cropDialog.getCrop();

				updatePreferredImage();
			}
		}
		catch(final IOException ioe){
			LOGGER.warn("Cannot read the image", ioe);

			MessageDialogs.show(this,
				I18N.tf("error.image", MediaPathDisplay.display(uri)),
				I18N.t("error.title"), JOptionPane.ERROR_MESSAGE);
		}
	}

	/**
	 * Opens a selection dialog to pick or create a MediaRecord.
	 */
	private void setNewItem(){
		@SuppressWarnings("unchecked")
		final RecordSelectionDialog dialog = RecordSelectionDialog.createWithAllowRecordCreation(
			parent, model,
			(record, handler) -> {
				if(record != null){
					documentId = record.getId();
					cropRect = null; // Reset crop when a new document is selected
					editCrop(); // Immediately prompt the user to select the crop
					//the crop could have been canceled: the preview is still to be shown
					if(imageButton.getIcon() == placeholderIcon)
						updatePreferredImage();
				}
			},
			MediaHandler.class);
		dialog.setVisible(true);
	}

	/** The thumbnails made, the last used 64 of them. */
	private static final int MAX_THUMBNAILS = 64;
	private static final Map<String, ImageIcon> THUMBNAILS = Collections.synchronizedMap(
		new LinkedHashMap<>(16, 0.75f, true){
			@Override
			protected boolean removeEldestEntry(final Map.Entry<String, ImageIcon> eldest){
				return (size() > MAX_THUMBNAILS);
			}
		});

	/** @return	When the file of a local image was last changed (0 for what is not a local file), so that a replaced file is read again. */
	private static long lastModifiedOf(final String uri){
		try{
			return new java.io.File(uri).lastModified();
		}
		catch(final RuntimeException ignored){
			return 0L;
		}
	}

	private void updatePreferredImage(){
		if(documentId == null){
			imageButton.setIcon(placeholderIcon);

			return;
		}

		final FLEFRecord document = model.getRecordById(documentId);
		if(document == null){
			imageButton.setIcon(placeholderIcon);

			return;
		}

		final String uri = MediaReader.extractUri(document);
		if(uri == null){
			imageButton.setIcon(placeholderIcon);

			return;
		}

		//(a thumbnail already made for this image, this crop and this version of the file is not decoded again: opening the records of
		//a file with big scans would otherwise decode every original each time)
		final String key = uri + '|' + cropRect + '|' + lastModifiedOf(uri);
		final ImageIcon known = THUMBNAILS.get(key);
		if(known != null){
			imageButton.setIcon(known);

			return;
		}

		try{
			cropDialog.loadData(uri, cropRect);
			final BufferedImage img = cropDialog.getImage();

			if(img != null){
				BufferedImage source = img;
				if(cropRect != null){
					// Intersect rectangle with image bounds to prevent RasterFormatException
					final Rectangle imgBounds = new Rectangle(0, 0, img.getWidth(), img.getHeight());
					final Rectangle validCrop = cropRect.intersection(imgBounds);

					if(!validCrop.isEmpty())
						source = img.getSubimage(validCrop.x, validCrop.y, validCrop.width, validCrop.height);
				}

				final int origWidth = source.getWidth();
				final int origHeight = source.getHeight();
				final double scale = Math.min((double)MAX_WIDTH / origWidth, (double)MAX_HEIGHT / origHeight);
				final int newWidth = Math.max(1, (int)(origWidth * scale));
				final int newHeight = Math.max(1, (int)(origHeight * scale));

				// Use Graphics2D for fast scaling instead of getScaledInstance
				final BufferedImage scaled = new BufferedImage(newWidth, newHeight, BufferedImage.TYPE_INT_ARGB);
				final Graphics2D g2 = scaled.createGraphics();
				g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
				g2.drawImage(source, 0, 0, newWidth, newHeight, null);
				g2.dispose();

				final ImageIcon icon = new ImageIcon(scaled);
				THUMBNAILS.put(key, icon);
				imageButton.setIcon(icon);
			}
			else
				imageButton.setIcon(placeholderIcon);
		}
		catch(final IOException e){
			imageButton.setIcon(placeholderIcon);
		}
	}

	/**
	 * Removes the selected image after user confirmation.
	 */
	private void removeItem(){
		if(hasImage()){
			final int response = MessageDialogs.confirm(this,
				I18N.t("confirmation.remove.image.message"),
				I18N.t("confirmation.remove.title"),
				JOptionPane.YES_NO_OPTION);
			if(response == JOptionPane.YES_OPTION)
				clearImage();
		}
	}

	private void clearImage(){
		documentId = null;
		cropRect = null;
		imageButton.setIcon(placeholderIcon);
	}

	private static Icon createPlaceholderIcon(final ImageIcon silhouette){
		//the silhouette in a dashed frame, no text (the tooltip says how to set the image)
		final BufferedImage img = new BufferedImage(MAX_WIDTH, MAX_HEIGHT, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g2 = img.createGraphics();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		if(silhouette != null && silhouette.getIconWidth() > 0){
			final int width = MAX_WIDTH - 20;
			final int height = Math.min(MAX_HEIGHT - 20, width * silhouette.getIconHeight() / silhouette.getIconWidth());
			g2.drawImage(silhouette.getImage(), (MAX_WIDTH - width) / 2, (MAX_HEIGHT - height) / 2, width, height, null);
		}
		g2.setColor(new Color(190, 190, 190));
		g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{4f, 3f}, 0f));
		g2.drawRect(1, 1, MAX_WIDTH - 3, MAX_HEIGHT - 3);
		g2.dispose();
		return new ImageIcon(img);
	}

}
