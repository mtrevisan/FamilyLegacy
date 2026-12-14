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
package io.github.mtrevisan.familylegacy.ui.tools.files;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.FLEFWriter;
import io.github.mtrevisan.familylegacy.io.FlefFiles;
import io.github.mtrevisan.familylegacy.io.grammar.DateTimeNormalizer;
import io.github.mtrevisan.familylegacy.io.grammar.EnumCaseNormalizer;
import io.github.mtrevisan.familylegacy.io.merger.manual.MergeGrammar;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.ModelHistory;
import io.github.mtrevisan.familylegacy.io.model.readers.HeaderReader;
import io.github.mtrevisan.familylegacy.preferences.AppPreferences;
import io.github.mtrevisan.familylegacy.preferences.MediaPathDisplay;
import io.github.mtrevisan.familylegacy.preferences.TagStore;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import io.github.mtrevisan.familylegacy.ui.helpers.ProgressDialog;
import io.github.mtrevisan.familylegacy.ui.helpers.SavedFileNotice;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.JCheckBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.Window;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Supplier;


/**
 * Coordinates the operations of the {@code File} menu.
 * <p>
 * The menu is different from the other menus of the application: it
 * does not operate on the model, it operates on the <b>document</b>
 * (the file the model came from). The controller therefore owns a
 * shared state that no other menu has: the current file.
 * <p>
 * <b>There are no unsaved changes.</b> Every change to the model is written to the file of the document by itself, a fraction of a
 * second after it is made (see {@link #documentChanged()}): the file is always, but for that moment, what is in memory, and no
 * command asks whether to save. What replaces the document or ends the application (New, Open, Exit, Import, Restore) first
 * writes what is still pending ({@link #confirmDiscardChanges()}).
 * <p>
 * The only document that has no file is the empty one the application starts with. The user is asked where to write it when the
 * application has started ({@link #offerFileAtStartup()}) or, if that was cancelled, at the first change, and from then on it is
 * saved as the others. If the user declines, the document stays in memory, and the changes are lost
 * unless the user chooses a file when closing or replacing it (the question is asked then).
 * <p>
 * The controller delegates all the model-specific work to the enclosing
 * frame through the callbacks and the {@link ModelHistory}, that tells whether the model differs from what is on the file.
 */
public final class FileMenuController{

	private static final Logger LOGGER = LoggerFactory.getLogger(FileMenuController.class);


	private static final String FLEF_EXTENSION = "flef";
	/** The choice of the user about putting a new file in a folder of its own, kept between sessions. */
	private static final String OWN_FOLDER_KEY = "file.own_folder";
	/** Set once the user was told that the folder is shared with other trees (it is said once). */
	private static final String OWN_FOLDER_ADVICE_KEY = "file.own_folder.advice_shown";
	/** How long a change waits for others before it is written, so that a burst of edits makes a single write. */
	private static final int AUTOSAVE_DELAY = 600;


	private final JFrame owner;
	private final Supplier<FLEFModel> currentModel;
	private final Consumer<FLEFModel> modelReplacer;
	private final ModelHistory history;

	private final RecentFilesManager recentFiles = new RecentFilesManager();

	private final Timer autosaveTimer;
	/** One thread writes, so that the writes are in the order the changes were made. */
	private final ExecutorService writer = Executors.newSingleThreadExecutor(runnable -> {
		final Thread thread = new Thread(runnable, "autosave");
		thread.setDaemon(true);
		return thread;
	});

	/** Whether what is in memory is on the file (see {@link #setSaveStateListener(Consumer)}). */
	public enum SaveState{
		/** There is nothing to tell: the document has no file and no changes. */
		NONE,
		SAVED,
		SAVING,
		/** The changes are only in memory: the write failed, or the user did not choose a file. */
		NOT_SAVED
	}


	/** The files already written in this session, whose previous version is kept (or was not worth keeping) as the name plus .bak. */
	private final Set<Path> backedUp = ConcurrentHashMap.newKeySet();
	private Consumer<File> fileListener = file -> {};
	private Consumer<SaveState> saveStateListener = state -> {};

	private File currentFile;
	/** Told when the document, still the same, is given another file (saved as, or the file chosen for a document that had none). */
	private Runnable sameDocumentFileListener = () -> {};

	/** Last directory used by a file chooser, so the next one opens there. */
	private File lastDirectory;

	/** The user did not choose a file for the document that has none: no more asking until it is closed or replaced. */
	private boolean saveDeclined;
	/** Whether the question of where to save is queued or open: the changes that come meanwhile do not queue it again. */
	private boolean askingWhere;
	/** An automatic save failed and the user knows: no more asking until one succeeds. */
	private boolean failureReported;


	/**
	 * @param owner	The window of the application.
	 * @param currentModel	The model that is open.
	 * @param modelReplacer	Replaces the open model (and the history) with another.
	 * @param history	The history of the open model: it knows whether what is in memory is what is on the file.
	 */
	public FileMenuController(final JFrame owner, final Supplier<FLEFModel> currentModel, final Consumer<FLEFModel> modelReplacer,
			final ModelHistory history){
		this.owner = owner;
		this.currentModel = currentModel;
		this.modelReplacer = modelReplacer;
		this.history = history;

		autosaveTimer = new Timer(AUTOSAVE_DELAY, e -> autoSave());
		autosaveTimer.setRepeats(false);
	}


	/* ======================================================================
	 *                          State queries
	 * ====================================================================== */

	/** Returns the file currently open, or {@code null} for a document that has none yet. */
	public File currentFile(){
		return currentFile;
	}

	/** Tells {@code listener} when the open document, which stays the same, goes to another file (what is kept per file must follow). */
	public void setSameDocumentFileListener(final Runnable listener){
		sameDocumentFileListener = (listener != null? listener: () -> {});
	}

	/** Returns the recent files manager, for the Recent submenu. */
	public RecentFilesManager recentFiles(){
		return recentFiles;
	}

	/** Tells {@code listener} the file of the open document every time it changes ({@code null} if it has none). */
	public void setCurrentFileListener(final Consumer<File> listener){
		fileListener = (listener != null? listener: file -> {});
		fileListener.accept(currentFile);
	}

	/** Tells {@code listener} whether what is in memory is on the file, every time it changes (on the event dispatch thread). */
	public void setSaveStateListener(final Consumer<SaveState> listener){
		saveStateListener = (listener != null? listener: state -> {});
		saveStateListener.accept(saveState());
	}

	private SaveState saveState(){
		if(currentFile == null)
			return (saveDeclined && history.isModified()? SaveState.NOT_SAVED: SaveState.NONE);
		return (history.isModified()? SaveState.SAVING: SaveState.SAVED);
	}

	private void setCurrentFile(final File file){
		currentFile = file;
		fileListener.accept(file);
		saveDeclined = false;
		failureReported = false;
		MediaPathDisplay.setDocumentFile(file);
		if(file != null){
			lastDirectory = file.getParentFile();
			recentFiles.add(file);
		}
		saveStateListener.accept(saveState());
	}


	/* ======================================================================
	 *                          Saving by itself
	 * ====================================================================== */

	/**
	 * Tells that the model may have changed (a step of the history, an undo, a redo, a restored backup): if it differs from the file,
	 * it is written soon. Call it on the event dispatch thread; it is quick.
	 */
	public void documentChanged(){
		if(!history.isModified())
			return;

		if(currentFile == null){
			//not here: this is called while an event is being dispatched
			if(!saveDeclined && !askingWhere){
				askingWhere = true;
				SwingUtilities.invokeLater(this::askWhereToSave);
			}

			return;
		}

		saveStateListener.accept(SaveState.SAVING);
		autosaveTimer.restart();
	}

	/** Writes the changes to the file, in the background, from the copy of the model that the history gives. */
	private void autoSave(){
		if(currentFile == null || !history.isModified())
			return;

		final File target = currentFile;
		final ModelHistory.SaveTicket ticket = history.prepareSave();
		writer.execute(() -> {
			try{
				write(target, ticket.view());

				SwingUtilities.invokeLater(() -> {
					failureReported = false;
					//a file the document has left in the meantime (Save as) is not the one that is up to date
					if(target.equals(currentFile)){
						history.markSaved(ticket);
						//more changes may have come while it was written: they are written next
						saveStateListener.accept(saveState());
					}
				});
			}
			catch(final IOException | RuntimeException e){
				SwingUtilities.invokeLater(() -> reportAutosaveFailure(e));
			}
		});
	}

	private void reportAutosaveFailure(final Exception e){
		LOGGER.warn("Automatic save of {} failed", currentFile, e);
		saveStateListener.accept(SaveState.NOT_SAVED);

		//it is tried again at the next change; the user is told once
		if(failureReported)
			return;

		failureReported = true;
		showError(I18N.t("error.file.autosave"), e);
	}

	/** Asks where to write a document that has no file, once it has something to write. */
	private void askWhereToSave(){
		try{
			if(currentFile != null || saveDeclined || !history.isModified())
				return;

			final File target = chooseSaveTarget(I18N.t("dialog.file.autosave.title"), lastDirectory, null);
			if(target == null){
				saveDeclined = true;
				saveStateListener.accept(SaveState.NOT_SAVED);
				//said once: from now on the changes are only in memory, and the user is asked again when leaving the document
				MessageDialogs.show(owner, I18N.t("warning.file.autosave_declined"), I18N.t("warning.file.autosave_declined.title"),
					JOptionPane.WARNING_MESSAGE);
				return;
			}

			if(writeTo(target)){
				setCurrentFile(target);
				sameDocumentFileListener.run();
			}
		}
		finally{
			askingWhere = false;
		}
	}

	/**
	 * Writes what is still pending, now, before the document is replaced or the application ends.
	 *
	 * @return	{@code true} if nothing is lost and the operation can go on; {@code false} if the user cancelled it, because the document
	 * 	has no file and the user did not want to choose one, or because the changes could not be written.
	 */
	public boolean confirmDiscardChanges(){
		autosaveTimer.stop();
		if(currentModel.get() == null)
			return true;

		if(currentFile == null)
			return (!history.isModified() || askWhatToDoWithTheDocument());

		//what is being written in the background first, then what is left; all of it off the event thread, behind a modal progress
		//dialog (a big file takes seconds to write, and the window must not freeze)
		final File target = currentFile;
		final ProgressDialog progress = new ProgressDialog(owner,
			I18N.t("dialog.file.save.title"), I18N.tf("dialog.file.save.progress", target.getName()));
		final boolean[] saved = {false};
		final Exception[] failure = {null};
		//ESC gives up what was being done (the opening, the exit): the writing goes on in the background, as an autosave, and an error is
		//reported as one
		final boolean[] gaveUp = {false};
		progress.onCancel(() -> {
			gaveUp[0] = true;
			progress.close();
		});
		//(the writer runs one task at a time: this one starts when the autosave in progress is over, and what that autosave posted to the
		//event thread has been posted before this task starts)
		writer.execute(() -> SwingUtilities.invokeLater(() -> {
			if(!history.isModified()){
				saved[0] = true;
				progress.close();
				return;
			}

			final ModelHistory.SaveTicket ticket = history.prepareSave();
			writer.execute(() -> {
				try{
					write(target, ticket.view());
					SwingUtilities.invokeLater(() -> {
						history.markSaved(ticket);
						saveStateListener.accept(saveState());
						saved[0] = true;
						progress.close();
					});
				}
				catch(final IOException | RuntimeException e){
					SwingUtilities.invokeLater(() -> {
						if(gaveUp[0])
							reportAutosaveFailure(e);
						else
							failure[0] = e;
						progress.close();
					});
				}
			});
		}));
		progress.setVisible(true);

		if(gaveUp[0]){
			autosaveTimer.restart();
			return false;
		}
		if(saved[0])
			return true;
		final Exception e = failure[0];
		saveStateListener.accept(SaveState.NOT_SAVED);
		return MessageDialogs.confirm(owner,
			I18N.tf("confirmation.autosave_failed.message", (e != null? e.getMessage(): StringUtils.EMPTY)),
			I18N.t("confirmation.autosave_failed.title"),
			JOptionPane.YES_NO_OPTION, JOptionPane.ERROR_MESSAGE) == JOptionPane.YES_OPTION;
	}

	/** The document has changes and no file: choose one, lose them, or give up what was being done (closing the question with ESC). */
	private boolean askWhatToDoWithTheDocument(){
		final int choice = MessageDialogs.option(owner,
			I18N.t("dialog.unsaved.message"), I18N.t("dialog.unsaved.title"),
			JOptionPane.YES_NO_OPTION,
			JOptionPane.WARNING_MESSAGE,
			null,
			new Object[]{I18N.t("button.save"), I18N.t("button.discard")},
			I18N.t("button.save"));

		if(choice == JOptionPane.CLOSED_OPTION)
			return false;
		if(choice == 0)
			return saveAs();

		// choice == 1: discard
		return true;
	}


	/* ======================================================================
	 *                          New / Open
	 * ====================================================================== */

	/** Creates a new empty document: the user chooses the file it is written to. */
	public void newFile(){
		if(!confirmDiscardChanges())
			return;

		final File target = chooseSaveTarget(I18N.t("dialog.file.new.title"), lastDirectory, null);
		if(target == null)
			return;

		final FLEFModel model = new FLEFModel();
		//the protocol requires the header in every file, also in one with no record
		model.setHeader(HeaderReader.create());
		if(!writeTo(target, model))
			return;

		modelReplacer.accept(model);
		setCurrentFile(target);
	}

	/** Opens a file through a chooser. */
	public void openFile(){
		if(!confirmDiscardChanges())
			return;

		final JFileChooser chooser = new JFileChooser(lastDirectory);
		chooser.setDialogTitle(I18N.t("dialog.file.open.title"));
		final FileNameExtensionFilter any = new FileNameExtensionFilter(I18N.t("file.filter.flef"), FLEF_EXTENSION, FlefFiles.COMPRESSED_EXTENSION);
		chooser.addChoosableFileFilter(any);
		chooser.addChoosableFileFilter(new FileNameExtensionFilter(I18N.t("text.file_filter.flef"), FLEF_EXTENSION));
		chooser.addChoosableFileFilter(new FileNameExtensionFilter(I18N.t("text.file_filter.flefz"), FlefFiles.COMPRESSED_EXTENSION));
		chooser.setFileFilter(any);
		if(chooser.showOpenDialog(owner) != JFileChooser.APPROVE_OPTION)
			return;

		openFile(chooser.getSelectedFile());
	}

	/**
	 * Opens a file of the recent files list. A file that is not there any more is not opened, and the user is asked whether to remove
	 * it from the list.
	 */
	public void openRecent(final File file){
		if(file == null)
			return;

		if(!file.exists()){
			reportMissingFile(file);

			return;
		}

		if(!confirmDiscardChanges())
			return;

		openFile(file);
	}

	/** Opens the given file directly, without a chooser (and without writing what is pending: the callers do). */
	public void openFile(final File file){
		if(file == null)
			return;
		if(!file.exists()){
			reportMissingFile(file);

			return;
		}

		final Window ownerWindow = owner;

		// Must be created on the EDT, before the worker starts. The
		// dialog is modal but pumps events while visible, so the worker
		// can update it from its own thread via update().
		final ProgressDialog progress = new ProgressDialog(ownerWindow,
			I18N.t("dialog.file.open.title"), I18N.tf("dialog.file.open.progress", file.getName()));

		final FLEFParser parser = new FLEFParser();
		final SwingWorker<FLEFModel, Void> worker = new SwingWorker<>(){
			@Override
			protected FLEFModel doInBackground() throws Exception{
				progress.update(0, I18N.t("progress.reading_file"));

				return parser.parse(file.toPath(), progress::update);
			}

			@Override
			protected void done(){
				// We are on the EDT: close the dialog, then apply the result.
				progress.close();
				//the user abandoned the opening (ESC): the file that was being read is thrown away, the open document stays
				if(isCancelled())
					return;

				try{
					final FLEFModel model = get();

					//the enum tokens read in another case are written in lowercase, as the protocol wants, and the date-times that lack the
					//time or the offset are completed (the user is told about the latter, with the other things found in the file)
					EnumCaseNormalizer.normalize(model, MergeGrammar.instance());
					final int completedDateTimes = DateTimeNormalizer.normalize(model, MergeGrammar.instance());

					final FileOpenAssessment assessment = FileOpenAssessment.of(parser, model, completedDateTimes);
					if(!confirmOpening(assessment))
						return;
					assessment.repairHeader(model);

					modelReplacer.accept(model);
					setCurrentFile(file);
				}
				catch(final InterruptedException ex){
					Thread.currentThread()
						.interrupt();
				}
				catch(final ExecutionException ex){
					final Throwable cause = (ex.getCause() != null? ex.getCause(): ex);
					if(cause instanceof IOException io)
						showError(I18N.t("error.file.open"), io);
					else
						showError(I18N.t("error.file.invalid_flef"),
							(cause instanceof RuntimeException re)? re: new RuntimeException(cause));
				}
				catch(final RuntimeException re){
					//the work that follows the reading (normalisation, assessment, replacing the model): the dialog is already closed, the
					//user must be told
					LOGGER.error("Opening of {} failed", file, re);
					showError(I18N.t("error.file.open"), re);
				}
			}
		};

		progress.onCancel(() -> worker.cancel(true));
		worker.execute();
		// Modal: blocks the caller until done() disposes the dialog.
		progress.setVisible(true);
	}

	/**
	 * Tells the user the problems found in the file (all in one dialog). If an id is found twice, the user chooses whether to open the
	 * file anyway or not (the default is not).
	 *
	 * @return	Whether the file is to be opened.
	 */
	private boolean confirmOpening(final FileOpenAssessment assessment){
		if(!assessment.hasProblems())
			return true;

		final String title = I18N.t("open.warnings.title");
		if(!assessment.mustAskToContinue()){
			MessageDialogs.show(owner, assessment.message(), title, JOptionPane.WARNING_MESSAGE);

			return true;
		}

		final String openAnyway = I18N.t("open.warnings.open_anyway");
		final String cancel = I18N.t("open.warnings.cancel");
		return (JOptionPane.showOptionDialog(owner, assessment.message(), title, JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,
			null, new Object[]{openAnyway, cancel}, cancel) == 0);
	}

	/**
	 * Tells the user that the file is not there. If it is in the recent files, asks whether to remove it from the list (the list
	 * keeps the files that were opened, and one can be moved or deleted in the meantime).
	 */
	private void reportMissingFile(final File file){
		if(!recentFiles.contains(file)){
			MessageDialogs.show(owner, I18N.tf("error.file.not_found", file.getAbsolutePath()), I18N.t("error.file.title"),
				JOptionPane.ERROR_MESSAGE);

			return;
		}

		final int remove = MessageDialogs.confirm(owner,
			I18N.tf("confirmation.recent_file_missing.message", file.getAbsolutePath()),
			I18N.t("confirmation.recent_file_missing.title"), JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
		if(remove == JOptionPane.YES_OPTION)
			recentFiles.remove(file);
	}


	/* ======================================================================
	 *                          Save as
	 * ====================================================================== */

	/**
	 * Writes the document to a file chosen by the user, which becomes the file of the document: the changes are saved to it from now
	 * on, and the previous file is left as it was last written.
	 */
	public boolean saveAs(){
		final File target = chooseSaveTarget(I18N.t("dialog.file.save.title"), lastDirectory, currentFile);
		if(target == null)
			return false;

		if(writeTo(target)){
			//the application data of the file (the tags) go with the copy
			if(currentFile != null)
				TagStore.copyMetaDirectory(currentFile.getAbsolutePath(), target.getAbsolutePath());
			setCurrentFile(target);
			sameDocumentFileListener.run();
			//where the file is, with the button to open its directory
			SavedFileNotice.show(owner, I18N.t("dialog.file.save.title"), I18N.tf("dialog.file.saved", target.getAbsolutePath()), target);
			return true;
		}
		return false;
	}


	/* ======================================================================
	 *                          Import
	 * ====================================================================== */

	/**
	 * Saves a model imported from another format (GEDCOM, Gramps XML) as a new FLEF file, chosen by the user, and opens that file
	 * as the current document.
	 * <p>
	 * The file chooser starts next to the imported file, with its name and the FLEF extension. If the user cancels the chooser, the
	 * import is discarded and the current document is left as it is.
	 *
	 * @param source	The file the model was imported from.
	 * @return	The new file, {@code null} if the save was cancelled or failed (the import is discarded).
	 */
	public File openImported(final FLEFModel importedModel, final File source){
		final File suggested = new File(source.getParentFile(),
			FilenameUtils.getBaseName(source.getName()) + "." + FLEF_EXTENSION);
		final File target = chooseSaveTarget(I18N.t("dialog.file.save_imported.title"), source.getParentFile(), suggested);
		if(target == null)
			return null;

		if(!writeTo(target, importedModel))
			return null;

		//the imported model is the document as it is: the file just written is not read again (the caller tells where the file is)
		modelReplacer.accept(importedModel);
		setCurrentFile(target);
		return target;
	}


	/**
	 * Asks the user for the FLEF file to save to, appending the extension when not typed and confirming the overwrite of an
	 * existing file.
	 *
	 * @param directory	The directory the chooser starts in, may be {@code null}.
	 * @param suggested	The file initially selected, may be {@code null}.
	 * @return	The file, or {@code null} if the user cancelled.
	 */
	private File chooseSaveTarget(final String title, final File directory, final File suggested){
		final JFileChooser chooser = new JFileChooser(directory);
		chooser.setDialogTitle(title);
		chooser.setAcceptAllFileFilterUsed(false);
		final FileNameExtensionFilter plainFilter = new FileNameExtensionFilter(I18N.t("text.file_filter.flef"), FLEF_EXTENSION);
		final FileNameExtensionFilter packedFilter = new FileNameExtensionFilter(I18N.t("text.file_filter.flefz"), FlefFiles.COMPRESSED_EXTENSION);
		chooser.addChoosableFileFilter(plainFilter);
		chooser.addChoosableFileFilter(packedFilter);
		//the form of the file that is open is the one proposed
		chooser.setFileFilter(suggested != null && FlefFiles.isCompressedName(suggested.getName())? packedFilter: plainFilter);
		if(suggested != null)
			chooser.setSelectedFile(suggested);
		//a project is best kept in a folder of its own, so that the file and what goes with it travel together
		final JCheckBox ownFolder = new JCheckBox(I18N.t("dialog.file.own_folder"),
			Boolean.parseBoolean(AppPreferences.getInstance().stringValue(OWN_FOLDER_KEY, Boolean.FALSE.toString())));
		ownFolder.setToolTipText(I18N.t("dialog.file.own_folder.tooltip"));
		chooser.setAccessory(ownFolder);
		if(chooser.showSaveDialog(owner) != JFileChooser.APPROVE_OPTION)
			return null;

		File target = chooser.getSelectedFile();
		// Append the FLEF extension when the user did not type one.
		if(!FlefFiles.isFlefName(target.getName()))
			target = new File(target.getParentFile(),
				target.getName() + "." + (chooser.getFileFilter() == packedFilter? FlefFiles.COMPRESSED_EXTENSION: FLEF_EXTENSION));

		AppPreferences.getInstance().setStringValue(OWN_FOLDER_KEY, Boolean.toString(ownFolder.isSelected()));
		if(ownFolder.isSelected())
			target = ProjectFolder.inOwnFolder(target);
		else if(!Boolean.parseBoolean(AppPreferences.getInstance().stringValue(OWN_FOLDER_ADVICE_KEY, Boolean.FALSE.toString()))
				&& ProjectFolder.sharesFolderWithOtherProjects(target)){
			//said once: the folder already holds other family trees
			AppPreferences.getInstance().setStringValue(OWN_FOLDER_ADVICE_KEY, Boolean.TRUE.toString());
			final File inOwnFolder = ProjectFolder.inOwnFolder(target);
			final int move = MessageDialogs.confirm(owner,
				I18N.tf("confirmation.own_folder.message", inOwnFolder.getParent()),
				I18N.t("confirmation.own_folder.title"), JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
			if(move == JOptionPane.YES_OPTION)
				target = inOwnFolder;
		}

		if(target.exists()){
			final int confirm = MessageDialogs.confirm(owner,
				I18N.t("confirmation.overwrite.save_as.message"),
				I18N.t("confirmation.overwrite.save_as.title"),
				JOptionPane.YES_NO_OPTION,
				JOptionPane.WARNING_MESSAGE);
			if(confirm != JOptionPane.YES_OPTION)
				return null;
		}
		//the folder of a project that goes in a folder of its own is made now
		if(target.getParentFile() != null && !target.getParentFile().isDirectory() && !target.getParentFile().mkdirs())
			LOGGER.warn("Could not create the folder {}", target.getParentFile());
		return target;
	}


	/* ======================================================================
	 *                          Exit
	 * ====================================================================== */

	/**
	 * Closes the window of the application, after what is pending has been written.
	 *
	 * @return	Whether the window was closed: {@code false} if the user cancelled, or the changes could not be written.
	 */
	public boolean exit(){
		if(!confirmDiscardChanges())
			return false;

		owner.dispose();
		return true;
	}


	/* ======================================================================
	 *                          Properties
	 * ====================================================================== */

	/** Opens the properties dialog for the current document. */
	public void showProperties(){
		FilePropertiesDialog.show(owner, currentFile, currentModel.get());
	}


	/* ======================================================================
	 *                          Internal
	 * ====================================================================== */

	private boolean writeTo(final File file){
		return writeTo(file, currentModel.get());
	}

	/** Writes the model with a progress window (a user asked for it, and waits for it). */
	private boolean writeTo(final File file, final FLEFModel model){
		if(model == null)
			return false;

		final ProgressDialog progress = new ProgressDialog(owner,
			I18N.t("dialog.file.save.title"), I18N.tf("dialog.file.save.progress", file.getName()));

		// Holder for the result, read after the modal dialog returns.
		final boolean[] success = { false };
		final Path path = file.toPath().toAbsolutePath().normalize();
		final boolean[] firstWrite = { false };

		final SwingWorker<Void, Void> worker = new SwingWorker<>(){
			@Override
			protected Void doInBackground() throws Exception{
				progress.update(0, I18N.t("progress.serializing"));
				//the text goes to the file as it is made: the file is not held in memory a second time as a string
				//a file that is explicitly written (new, save as, import) is not backed up: the user chose it
				firstWrite[0] = backedUp.add(path);
				FlefFiles.write(file.toPath(),
					writer -> FLEFWriter.createCompact().write(model, writer, (percent, text) -> {
						progress.checkCancelled();
						progress.update(percent, text);
					}));
				return null;
			}

			@Override
			protected void done(){
				progress.close();
				try{
					get();
					//only the open document is saved by this: an imported model, written to its new file, is not the open one
					if(model == currentModel.get()){
						history.markSaved();
						saveStateListener.accept(saveState());
					}
					success[0] = true;
				}
				catch(final InterruptedException ex){
					Thread.currentThread()
						.interrupt();
				}
				catch(final ExecutionException ex){
					final Throwable cause = (ex.getCause() != null? ex.getCause(): ex);
					//abandoned by the user (ESC): the file is as it was, and a later save may still keep its previous version
					if(cause instanceof CancellationException){
						if(firstWrite[0])
							backedUp.remove(path);
						return;
					}
					if(cause instanceof IOException io)
						showError(I18N.t("error.file.save"), io);
					else
						showError(I18N.t("error.file.save"), new RuntimeException(cause));
				}
			}
		};

		//the write is stopped at its next step, and the temporary file removed: the operation ends with a CancellationException
		progress.onCancel(() -> {});
		worker.execute();
		// Modal: pumps events until done() disposes the dialog.
		progress.setVisible(true);

		return success[0];
	}

	/**
	 * Keeps the previous version of a file, once for each session: the first time the application overwrites a file it did not write
	 * itself in this session, the file is copied to the same name plus .bak (the copy of an older session is replaced), so that opening
	 * a file and editing it does not lose what was there.
	 */
	private void backupOnce(final File file){
		final Path path = file.toPath().toAbsolutePath().normalize();
		if(!backedUp.add(path))
			return;

		try{
			if(Files.isRegularFile(path) && Files.size(path) > 0)
				Files.copy(path, path.resolveSibling(file.getName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
		}
		catch(final IOException e){
			//the write is not stopped by a copy that cannot be made
			LOGGER.warn("Could not keep the previous version of {}: {}", file, e.getMessage());
		}
	}

	/** Writes the model, on the calling thread. */
	private void write(final File file, final FLEFModel model) throws IOException{
		backupOnce(file);
		FlefFiles.write(file.toPath(), writer -> FLEFWriter.createCompact().write(model, writer));
	}

	private void showError(final String message, final Exception ex){
		MessageDialogs.show(owner,
			message + ":" + StringUtils.LF + ex.getMessage(),
			I18N.t("error.file.title"), JOptionPane.ERROR_MESSAGE);
	}

}
