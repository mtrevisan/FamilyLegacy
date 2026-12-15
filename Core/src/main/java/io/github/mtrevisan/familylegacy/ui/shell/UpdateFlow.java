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
package io.github.mtrevisan.familylegacy.ui.shell;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.ui.dialogs.help.UpdateDownloadDialog;
import io.github.mtrevisan.familylegacy.ui.helpers.BackgroundTask;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import io.github.mtrevisan.familylegacy.ui.helpers.ProjectInfo;
import io.github.mtrevisan.updater.GitHubReleases;
import io.github.mtrevisan.updater.InstallerDownloader;
import io.github.mtrevisan.updater.InstallerLauncher;
import io.github.mtrevisan.updater.ReleaseInfo;
import io.github.mtrevisan.updater.SignatureCheck;
import io.github.mtrevisan.updater.Transport;
import io.github.mtrevisan.updater.UpdateCheck;
import io.github.mtrevisan.updater.UpdateChecker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;


/**
 * Help &gt; Check for Updates: looks for a newer release on GitHub, shows what it brings, downloads its installer, closes the application
 * and starts the installer.
 * <p>
 * The network work is done off the event thread; every dialog is shown on it.
 * </p>
 */
final class UpdateFlow{

	private static final Logger LOGGER = LoggerFactory.getLogger(UpdateFlow.class);

	private static final long OLD_DOWNLOAD_MILLIS = 24L * 60 * 60 * 1000;
	private static final int NOTES_COLUMNS = 60;
	private static final int NOTES_ROWS = 12;

	private final FamilyLegacyFrame frame;
	private final GitHubReleases releases;
	private final Transport transport;
	private final AutomaticUpdatePolicy policy = AutomaticUpdatePolicy.application();
	/** Only one check at a time: the menu item stays enabled while the answer is awaited. */
	private boolean busy;


	UpdateFlow(final FamilyLegacyFrame frame){
		this(frame, GitHubReleases.application(), Transport.http());
	}

	UpdateFlow(final FamilyLegacyFrame frame, final GitHubReleases releases, final Transport transport){
		this.frame = frame;
		this.releases = releases;
		this.transport = transport;
	}

	/**
	 * Looks for a newer release at startup, if the user did not turn it off and the last check is old enough (see
	 * {@link AutomaticUpdatePolicy}); call it on the event thread. It says nothing unless there is something to install: no message if
	 * the application is up to date, nor if GitHub cannot be reached.
	 */
	void startAutomatic(){
		if(busy || !policy.isDue())
			return;

		busy = true;
		policy.recordAttempt();
		final String current = ProjectInfo.getAppVersion();
		new SwingWorker<UpdateCheck, Void>(){
			@Override
			protected UpdateCheck doInBackground() throws IOException{
				return new UpdateChecker(releases).check(current);
			}

			@Override
			protected void done(){
				busy = false;
				try{
					final UpdateCheck check = get();
					if(check.status() == UpdateCheck.Status.UPDATE_AVAILABLE)
						offerUpdate(check.release(), current);
				}
				catch(final InterruptedException e){
					Thread.currentThread()
						.interrupt();
				}
				catch(final ExecutionException e){
					LOGGER.info("Automatic check for updates failed: {}", (e.getCause() != null? e.getCause().getMessage(): e.getMessage()));
				}
			}
		}.execute();
	}

	/** Starts the check; call it on the event thread. */
	void start(){
		if(busy)
			return;

		busy = true;
		frame.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
		final String current = ProjectInfo.getAppVersion();
		new SwingWorker<UpdateCheck, Void>(){
			@Override
			protected UpdateCheck doInBackground() throws IOException{
				return new UpdateChecker(releases).check(current);
			}

			@Override
			protected void done(){
				busy = false;
				frame.setCursor(Cursor.getDefaultCursor());
				try{
					show(get(), current);
				}
				catch(final InterruptedException e){
					Thread.currentThread()
						.interrupt();
				}
				catch(final ExecutionException e){
					final Throwable cause = (e.getCause() != null? e.getCause(): e);
					error("menu.help.check.updates.failed", cause.getMessage());
				}
			}
		}.execute();
	}


	private void show(final UpdateCheck check, final String current){
		switch(check.status()){
			case NO_RELEASE -> info(I18N.t("menu.help.check.updates.none"));
			case UP_TO_DATE -> info(I18N.tf("menu.help.check.updates.current", current));
			case UNKNOWN_CURRENT_VERSION -> offerPage(I18N.tf("menu.help.check.updates.unknown", check.release().version().toString()),
				check.release());
			case UPDATE_AVAILABLE -> offerUpdate(check.release(), current);
		}
	}

	private void offerUpdate(final ReleaseInfo release, final String current){
		final String headline = I18N.tf("menu.help.check.updates.available", current, release.version().toString());
		if(!release.isInstallable() || !InstallerLauncher.isSupportedPlatform()){
			offerPage(headline + "<br>" + I18N.t("menu.help.check.updates.manual"), release);
			return;
		}

		//Esc (or closing the window) is "later": it needs no button
		final Object[] options = {I18N.t("menu.help.check.updates.install"), I18N.t("menu.help.check.updates.page")};
		final int choice = MessageDialogs.option(frame, message(headline, release),
			I18N.t("menu.help.check.updates.title"), JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null, options, options[0]);
		if(choice == 0)
			downloadAndInstall(release);
		else if(choice == 1)
			openPage(release.pageUrl());
	}

	private void offerPage(final String message, final ReleaseInfo release){
		final Object[] options = {I18N.t("menu.help.check.updates.page")};
		final int choice = MessageDialogs.option(frame, message(message, release), I18N.t("menu.help.check.updates.title"),
			JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null, options, options[0]);
		if(choice == 0)
			openPage(release.pageUrl());
	}

	/** @return	The headline (HTML) over the release notes, if there are any. */
	private static JPanel message(final String headline, final ReleaseInfo release){
		final JPanel panel = new JPanel(new BorderLayout(0, 8));
		panel.add(new JLabel("<html>" + headline + "</html>"), BorderLayout.NORTH);
		if(!release.notes().isBlank()){
			final JTextArea notes = new JTextArea(release.notes().strip(), NOTES_ROWS, NOTES_COLUMNS);
			notes.setEditable(false);
			notes.setLineWrap(true);
			notes.setWrapStyleWord(true);
			notes.setCaretPosition(0);
			final JScrollPane scroll = new JScrollPane(notes);
			scroll.setBorder(BorderFactory.createTitledBorder(I18N.t("menu.help.check.updates.notes")));
			panel.add(scroll, BorderLayout.CENTER);
		}
		return panel;
	}


	/**
	 * The installer that was launched cannot be deleted by the application that is closing (the installer needs it): the folders of the
	 * downloads of the previous runs are taken away when the next download starts.
	 */
	private static void sweepOldDownloads(){
		final Path temporary = Path.of(System.getProperty("java.io.tmpdir"));
		final long limit = System.currentTimeMillis() - OLD_DOWNLOAD_MILLIS;
		try(final var children = Files.list(temporary)){
			for(final Path child : children.toList())
				if(child.getFileName().toString().startsWith("familylegacy-update") && Files.isDirectory(child)
						&& Files.getLastModifiedTime(child).toMillis() < limit)
					deleteQuietly(child);
		}
		catch(final IOException ignored){
			//a leftover in the temporary folder is harmless
		}
	}

	private void downloadAndInstall(final ReleaseInfo release){
		sweepOldDownloads();

		final Path directory;
		try{
			directory = Files.createTempDirectory("familylegacy-update");
		}
		catch(final IOException e){
			error("menu.help.check.updates.download.failed", e.getMessage());
			return;
		}

		final AtomicBoolean cancelled = new AtomicBoolean();
		final UpdateDownloadDialog dialog = new UpdateDownloadDialog(frame, I18N.t("menu.help.check.updates.download.title"),
			I18N.tf("menu.help.check.updates.download.message", release.version().toString()), () -> cancelled.set(true));

		final SwingWorker<Path, Void> worker = new SwingWorker<>(){
			@Override
			protected Path doInBackground() throws IOException{
				return new InstallerDownloader(transport).download(release, directory, dialog::progress, cancelled::get);
			}

			@Override
			protected void done(){
				dialog.close();
			}
		};
		worker.execute();
		//(modal: it returns once the worker has closed it)
		dialog.setVisible(true);

		final Path installer;
		try{
			installer = worker.get();
		}
		catch(final InterruptedException e){
			Thread.currentThread()
				.interrupt();
			return;
		}
		catch(final ExecutionException e){
			if(!(e.getCause() instanceof InstallerDownloader.DownloadCancelledException))
				error("menu.help.check.updates.download.failed", (e.getCause() != null? e.getCause().getMessage(): e.getMessage()));
			deleteQuietly(directory);
			return;
		}

		//Esc (or closing the window) is "later": it needs no button
		final Object[] options = {I18N.t("menu.help.check.updates.run")};
		final int choice = MessageDialogs.option(frame,
			I18N.tf("menu.help.check.updates.downloaded", release.version().toString()), I18N.t("menu.help.check.updates.title"),
			JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null, options, options[0]);
		if(choice != 0){
			deleteQuietly(directory);
			return;
		}

		//a bad signature blocks the installer, a missing one (or one that cannot be checked) is for the user to accept
		if(!signatureAccepted(installer)){
			deleteQuietly(directory);
			return;
		}

		//(what the download verified: the file is hashed again right before it starts)
		final String verified = release.sha256();
		//the application asks about what is left to do and can be canceled by the user: the installer starts only if it really closes
		frame.exitApplicationAndRun(() -> {
			try{
				InstallerLauncher.launch(installer, verified);
				return true;
			}
			catch(final InstallerLauncher.InstallerChangedException e){
				error("menu.help.check.updates.changed");
				deleteQuietly(directory);
				return false;
			}
			catch(final IOException e){
				error("menu.help.check.updates.launch_failed", e.getMessage(), installer.toString());
				return false;
			}
		});
	}

	/**
	 * Checks the digital signature of the installer (Windows, {@code .exe} and {@code .msi}).
	 *
	 * @return	Whether the installer may be run: it is signed, or the user accepted the warning of a missing or unverifiable signature; a
	 * 	bad signature is refused with a message.
	 */
	private boolean signatureAccepted(final Path installer){
		final SignatureCheck.Verdict verdict;
		//(PowerShell can take seconds: the window stays alive meanwhile)
		verdict = BackgroundTask.compute(frame, () -> InstallerLauncher.checkSignature(installer, SignatureCheck.application()));

		return switch(verdict.kind()){
			case VALID, NOT_APPLICABLE -> true;
			case REJECTED -> {
				error("menu.help.check.updates.signature.rejected", verdict.detail());
				yield false;
			}
			case NOT_SIGNED -> MessageDialogs.confirm(frame, I18N.t("menu.help.check.updates.signature.unsigned"),
				I18N.t("menu.help.check.updates.signature.title"), JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE)
				== JOptionPane.YES_OPTION;
			case UNVERIFIABLE -> MessageDialogs.confirm(frame, I18N.tf("menu.help.check.updates.signature.unverifiable", verdict.detail()),
				I18N.t("menu.help.check.updates.signature.title"), JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE)
				== JOptionPane.YES_OPTION;
		};
	}

	private static void deleteQuietly(final Path directory){
		try(final var files = Files.list(directory)){
			for(final Path file : files.toList())
				Files.deleteIfExists(file);
			Files.deleteIfExists(directory);
		}
		catch(final IOException ignored){
			//a leftover in the temporary folder is harmless
		}
	}


	private void openPage(final URI url){
		if(Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)){
			try{
				Desktop.getDesktop()
					.browse(url);
				return;
			}
			catch(final IOException ignored){
				//falls through to the message
			}
		}
		MessageDialogs.show(frame, I18N.tf("error.unable_to_open_url", url, ""),
			I18N.t("error.title"), JOptionPane.ERROR_MESSAGE);
	}

	private void info(final String message){
		MessageDialogs.show(frame, message, I18N.t("menu.help.check.updates.title"), JOptionPane.INFORMATION_MESSAGE);
	}

	private void error(final String key, final Object... arguments){
		MessageDialogs.show(frame, I18N.tf(key, arguments), I18N.t("error.title"), JOptionPane.ERROR_MESSAGE);
	}

}
