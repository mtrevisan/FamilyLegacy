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
package io.github.mtrevisan.familylegacy.ui.tools.files.importation;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.importer.FileImporter;
import io.github.mtrevisan.familylegacy.importer.ImportReport;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.FlefFiles;
import io.github.mtrevisan.familylegacy.io.merger.FileJoin;
import io.github.mtrevisan.familylegacy.io.merger.manual.MergeGrammar;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.quality.IncomingMedia;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolContext;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolOperation;
import io.github.mtrevisan.familylegacy.ui.helpers.ComponentOrientations;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import io.github.mtrevisan.familylegacy.ui.helpers.ProgressDialog;
import io.github.mtrevisan.familylegacy.ui.tools.maintenance.merge.RecordMergeWorkflow;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileFilter;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.Window;
import java.io.File;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;


/**
 * Adds another file (FLEF, or one of the formats of the importers) to the open one: the people, places and sources that the two have in
 * common are united, the rest is added, and the user is told whether the people of the other file join the tree of the open one (see
 * {@link FileJoin}).
 * <p>
 * Nothing is written until the user has seen the result of the comparison and confirmed it. What is written is one step of the history
 * (Edit &gt; Undo takes it back), the ids of the open file never change, and the people that match nobody get a tag with the date, to be
 * found and checked. The pairs that are probable but not certain are left as identity hypotheses, and can be reviewed side by side, one
 * by one, right after.
 */
public final class ImportIntoOpenFileTool implements ToolOperation{

	private static final Logger LOGGER = LoggerFactory.getLogger(ImportIntoOpenFileTool.class);

	private static final String FLEF_EXTENSION = "flef";


	private final List<FileImporter> importers;


	/** @param importers	The importers that are installed: the FLEF files can be added also with none. */
	public ImportIntoOpenFileTool(final List<FileImporter> importers){
		this.importers = List.copyOf(importers);
	}


	@Override
	public String getName(){
		return I18N.t("menu.file.import.into");
	}

	@Override
	public boolean isEnabled(final ToolContext context){
		return (context != null && context.hasModel() && MergeGrammar.instance() != null);
	}

	@Override
	public void run(final ToolContext context){
		final JFileChooser chooser = new JFileChooser();
		chooser.setDialogTitle(I18N.t("dialog.join.chooser"));
		chooser.setAcceptAllFileFilterUsed(false);
		final List<String> extensions = new ArrayList<>(List.of(FLEF_EXTENSION, FlefFiles.COMPRESSED_EXTENSION));
		for(final FileImporter importer : importers)
			extensions.addAll(importer.fileExtensions());
		final FileNameExtensionFilter all = new FileNameExtensionFilter(I18N.t("import.files.all"), extensions.stream()
			.distinct()
			.toArray(String[]::new));
		chooser.addChoosableFileFilter(all);
		final FileNameExtensionFilter flefFilter = new FileNameExtensionFilter(I18N.t("file.filter.flef"), FLEF_EXTENSION, FlefFiles.COMPRESSED_EXTENSION);
		chooser.addChoosableFileFilter(flefFilter);
		final Map<FileFilter, FileImporter> filters = new HashMap<>(importers.size());
		for(final FileImporter importer : importers){
			final FileNameExtensionFilter filter = new FileNameExtensionFilter(importer.fileDescription(),
				importer.fileExtensions().toArray(String[]::new));
			chooser.addChoosableFileFilter(filter);
			filters.put(filter, importer);
		}
		chooser.setFileFilter(all);
		if(chooser.showOpenDialog(context.owner()) != JFileChooser.APPROVE_OPTION)
			return;

		final File file = chooser.getSelectedFile();
		final String documentPath = context.documentPath();
		if(documentPath != null && Path.of(documentPath).toAbsolutePath().normalize().equals(file.toPath().toAbsolutePath().normalize())){
			MessageDialogs.show(context.owner(), I18N.t("error.join.same_file"), I18N.t("dialog.join.chooser"), JOptionPane.WARNING_MESSAGE);
			return;
		}

		//a format chosen in the filter is the user's word; a FLEF file is read as it is; any other one needs the importer that knows it
		FileImporter importer = filters.get(chooser.getFileFilter());
		if(importer == null && !isFlef(file)){
			importer = importerOf(file);
			if(importer == null){
				MessageDialogs.show(context.owner(), I18N.tf("error.join.unsupported", file.getName()), I18N.t("error.import.title"),
					JOptionPane.ERROR_MESSAGE);
				return;
			}
		}

		final Window owner = (context.owner() instanceof Window w
			? w
			: SwingUtilities.getWindowAncestor(context.owner()));
		new Session(context, owner, file, importer)
			.read();
	}

	private FileImporter importerOf(final File file){
		return importers.stream()
			.filter(importer -> importer.accepts(file.toPath()))
			.findFirst()
			.orElse(null);
	}

	private static boolean isFlef(final File file){
		return FlefFiles.isFlefName(file.getName());
	}


	/** What is going on between the choice of the file and the end of the join. */
	private static final class Session{

		private final ToolContext context;
		private final Window owner;
		private final File file;
		/** {@code null} for a FLEF file. */
		private final FileImporter importer;
		private final ImportReport report = new ImportReport();

		private FLEFModel incoming;


		private Session(final ToolContext context, final Window owner, final File file, final FileImporter importer){
			this.context = context;
			this.owner = owner;
			this.file = file;
			this.importer = importer;
		}


		/** First step: the other file is read. */
		private void read(){
			background(I18N.t("dialog.join.chooser"), I18N.tf("dialog.join.progress.read", file.getName()), progress -> {
				if(importer != null)
					return importer.read(file.toPath(), progress::update, report);
				return new FLEFParser().parse(file.toPath(), progress::update);
			}, model -> {
				incoming = model;
				if(importer != null)
					ImportFileTool.resolveEmbeddedFiles(owner, incoming, report, file.getParentFile());
				//the relative paths of the media of the other file are relative to its folder, not to the one of the open file
				final String documentPath = context.documentPath();
				IncomingMedia.rebase(incoming, file.toPath().toAbsolutePath().getParent(),
					(documentPath != null? Path.of(documentPath).toAbsolutePath().getParent(): null));
				compare(FileJoin.Mode.UNITE_CERTAIN);
			}, "error.import.title");
		}

		/** Second step: the two files are compared, in memory. */
		private void compare(final FileJoin.Mode mode){
			final FLEFModel open = context.model();
			background(I18N.t("dialog.join.chooser"), I18N.t("dialog.join.progress.compare"),
				progress -> FileJoin.preview(MergeGrammar.instance(), open, incoming, mode, Clock.systemDefaultZone()),
				preview -> decide(preview, mode), "error.join.title");
		}

		/** Third step: the user sees the result and decides. */
		private void decide(final FileJoin.Preview preview, final FileJoin.Mode mode){
			final String tag = I18N.tf("text.join.tag", LocalDate.now());
			final JoinPreviewDialog dialog = new JoinPreviewDialog(owner, file.getName(), preview.report().mergedModel(), preview, mode, tag,
				report.issues().size() + report.overflow());
			dialog.setVisible(true);
			switch(dialog.choice()){
				case AGAIN -> compare(dialog.selectedMode());
				case ADD -> add(preview, (dialog.tagNewPeople()? tag: null), dialog.selection());
				case CANCEL -> {}
			}
		}

		/** Last step: the result is written, as a single change. */
		private void add(final FileJoin.Preview preview, final String tag, final FileJoin.Selection selection){
			final FLEFModel open = context.model();
			final FileJoin.Applied applied = FileJoin.apply(MergeGrammar.instance(), open, preview, tag, selection);
			context.modelChanged();

			int united = 0;
			for(final int count : preview.united().values())
				united += count;
			MessageDialogs.show(owner, I18N.tf("dialog.join.done", applied.recordsAdded(), applied.recordsChanged(), united,
				applied.tagged()), I18N.t("dialog.join.chooser"), JOptionPane.INFORMATION_MESSAGE);
			if(!report.isEmpty())
				ImportReportDialog.show(owner, report, null, file.getName(), LocalDate.now()
					.toString(), null);

			//(the pairs united now are not asked about again)
			final List<FileJoin.Probable> left = preview.probable().stream()
				.filter(pair -> !selection.unite().contains(pair.hypothesisId()))
				.toList();
			review(left);
		}

		/** The probable pairs, one by one, side by side: the user may stop at any time (closing the question). */
		private void review(final List<FileJoin.Probable> probable){
			final FLEFModel open = context.model();
			final String start = I18N.t("dialog.join.review.start");
			final String skip = I18N.t("dialog.join.review.skip");
			boolean changed = false;
			for(int i = 0, size = probable.size(); i < size; i ++){
				final FileJoin.Probable pair = probable.get(i);
				final FLEFRecord target = open.getRecordById(pair.openId());
				final FLEFRecord source = open.getRecordById(pair.incomingId());
				//(an earlier union may have absorbed one of the two)
				if(target == null || source == null || !RecordMergeWorkflow.canMerge(source, target))
					continue;

				final int answer = MessageDialogs.option(owner, I18N.tf("dialog.join.review.message", i + 1, size, name(target), name(source),
					String.format(Locale.ROOT, "%.0f%%", pair.probability() * 100.)), I18N.t("dialog.join.review.title"),
					JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, new Object[]{start, skip}, start);
				//(closing the question, ESC, stops the review)
				if(answer != 0 && answer != 1)
					break;

				if(answer == 0 && RecordMergeWorkflow.merge(owner, open, source, target)){
					changed = true;
					//one step of the history for each union
					context.modelChanged();
				}
			}
			if(changed)
				context.modelChanged();
		}

		private static String name(final FLEFRecord record){
			final String name = FileJoin.nameOf(record);
			return (Strings.CS.equals(name, record.getId())? ComponentOrientations.isolated("[" + record.getId() + "]"): name + StringUtils.SPACE + ComponentOrientations.isolated("[" + record.getId() + "]"));
		}

		/** Does the work out of the event dispatch thread, behind a progress dialog that the user can abandon with ESC. */
		private <T> void background(final String title, final String message, final Work<T> work, final Consumer<T> then,
				final String errorTitleKey){
			final ProgressDialog progress = new ProgressDialog(owner, title, message);
			final SwingWorker<T, Void> worker = new SwingWorker<>(){
				@Override
				protected T doInBackground() throws Exception{
					return work.run(progress);
				}

				@Override
				protected void done(){
					progress.close();
					if(isCancelled())
						return;

					try{
						then.accept(get());
					}
					catch(final InterruptedException ie){
						Thread.currentThread()
							.interrupt();
					}
					catch(final ExecutionException ee){
						LOGGER.error("Adding {} to the open file failed", file, ee);
						final Throwable cause = (ee.getCause() != null? ee.getCause(): ee);
						MessageDialogs.show(owner, I18N.tf("error.join.message", file.getName()) + StringUtils.LF + cause.getMessage(),
							I18N.t(errorTitleKey), JOptionPane.ERROR_MESSAGE);
					}
					catch(final RuntimeException re){
						//what follows the work (the preview, the apply): the dialog is already closed
						LOGGER.error("Adding {} to the open file failed", file, re);
						MessageDialogs.show(owner, I18N.tf("error.join.message", file.getName()) + StringUtils.LF + re.getMessage(),
							I18N.t(errorTitleKey), JOptionPane.ERROR_MESSAGE);
					}
				}
			};
			progress.onCancel(() -> worker.cancel(true));
			worker.execute();
			progress.setVisible(true);
		}

	}

	@FunctionalInterface
	private interface Work<T>{

		T run(ProgressDialog progress) throws Exception;

	}

}
