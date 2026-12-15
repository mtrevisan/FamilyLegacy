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
package io.github.mtrevisan.familylegacy;

import io.github.mtrevisan.calendars.CalendarType;
import io.github.mtrevisan.calendars.gregorian.GregorianCalendarParser;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.imaging.FaceDetectors;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.HeaderReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.ui.components.projections.common.PlaceholderImages;
import io.github.mtrevisan.familylegacy.ui.components.projections.common.TreeIcons;
import io.github.mtrevisan.familylegacy.ui.components.projections.individualtree.TreeType;
import io.github.mtrevisan.familylegacy.ui.helpers.AppIcon;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import io.github.mtrevisan.familylegacy.ui.helpers.WindowSizing;
import io.github.mtrevisan.familylegacy.ui.preferences.AppearanceManager;
import io.github.mtrevisan.familylegacy.ui.preferences.ThemeManager;
import io.github.mtrevisan.familylegacy.ui.shell.FamilyLegacyFrame;
import io.github.mtrevisan.familylegacy.ui.shell.SplashWindow;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.io.File;


/**
 * Entry point of the packaged application (the Windows executable).
 * <p>
 * It opens an empty document, or the FLEF file given as the first argument (so that a double click on a file, or
 * {@code FamilyLegacy.exe file.flef}, opens it). The other documents are opened from the File menu.
 */
public final class FamilyLegacyApplication{

	private static final Logger LOGGER = LoggerFactory.getLogger(FamilyLegacyApplication.class);


	private FamilyLegacyApplication(){}


	/** Classes whose static initializers are slow (image decoding, locale tables): warmed up away from the event dispatch thread. */
	private static final String[] WARM_UP_CLASSES = {
		PlaceholderImages.class.getName(),
		TreeIcons.class.getName(),
		GregorianCalendarParser.class.getName(),
		CalendarType.class.getName(),
		DateReader.class.getName(),
		//the icon of the main window, drawn at all its sizes
		AppIcon.class.getName() + "$WindowImages"
	};


	static void main(final String[] args){
		final File fileToOpen = (args.length > 0? new File(args[0]): null);

		SwingUtilities.invokeLater(() -> {
			//the look of the application: light, dark or the one of the operating system (before any window is created)
			ThemeManager.applySaved();

			//apply persisted language and font before any window is created
			AppearanceManager.applySaved();
			//the dialogs and windows are fitted to the screen as they open
			WindowSizing.install();

			FLEFRecord.onMultipleChildren(record -> MessageDialogs.show(null,
				I18N.tf("error.record_multiple_children", record), I18N.t("error.title"), JOptionPane.ERROR_MESSAGE));

			final SplashWindow splash = new SplashWindow();
			splash.setProgress(0, WARM_UP_CLASSES.length + 1);
			splash.setVisible(true);

			warmUp(splash, () -> {
				splash.dispose();
				openFrame(fileToOpen);
			});
		});
	}

	/** @return	The empty document the application starts with: no record, but the header that the protocol requires in every file. */
	private static FLEFModel newDocument(){
		final FLEFModel model = new FLEFModel();
		model.setHeader(HeaderReader.create());
		return model;
	}

	private static void openFrame(final File fileToOpen){
		final FamilyLegacyFrame frame = new FamilyLegacyFrame(TreeType.FAMILY, newDocument());
		frame.setVisible(true);

		if(fileToOpen != null){
			if(fileToOpen.isFile())
				frame.openFile(fileToOpen);
			else
				LOGGER.warn("File not found, ignored: {}", fileToOpen);
		}

		//after the window is shown, so it does not interfere with the creation of the UI fonts
		SwingUtilities.invokeLater(AppearanceManager::preloadFontFamilies);
		//last: the window is complete (and the file, if any, is being opened) before a dialog can appear on it
		//the tour is for who starts from nothing: not offered when a file is opened (it stays in the Help menu)
		//the file is not asked here: the start page comes first, and the file is asked at the first change
		if(fileToOpen == null)
			SwingUtilities.invokeLater(frame::startGuidedTourOnce);
		SwingUtilities.invokeLater(frame::checkForUpdatesAtStartup);
	}

	/**
	 * Initializes the classes that would otherwise freeze the UI for seconds the first time an individual is shown, off the event
	 * dispatch thread, advancing the splash progress after each one; then runs {@code onDone} on the event dispatch thread.
	 */
	private static void warmUp(final SplashWindow splash, final Runnable onDone){
		final Thread thread = new Thread(() -> {
			int done = 0;
			for(final String className : WARM_UP_CLASSES){
				try{
					Class.forName(className, true, FamilyLegacyApplication.class.getClassLoader());
				}
				catch(final ClassNotFoundException | LinkageError e){
					LOGGER.debug("Cannot warm up {}", className, e);
				}
				final int value = ++done;
				SwingUtilities.invokeLater(() -> splash.setProgress(value, WARM_UP_CLASSES.length + 1));
			}
			//the face detector (plugin, native libraries, model) is the slowest step: ready before the first crop dialog
			FaceDetectors.warmUp();
			SwingUtilities.invokeLater(() -> splash.setProgress(WARM_UP_CLASSES.length + 1, WARM_UP_CLASSES.length + 1));
			SwingUtilities.invokeLater(onDone);
		}, "warm-up");
		thread.setDaemon(true);
		thread.start();
	}

}
