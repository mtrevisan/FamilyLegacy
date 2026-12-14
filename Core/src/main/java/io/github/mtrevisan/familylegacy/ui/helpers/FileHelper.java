/**
 * Copyright (c) 2021 Mauro Trevisan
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
package io.github.mtrevisan.familylegacy.ui.helpers;

import org.apache.commons.io.FilenameUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.SystemUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.filechooser.FileSystemView;
import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.TimeUnit;


public final class FileHelper{

	private static final Logger LOGGER = LoggerFactory.getLogger(FileHelper.class);


	/** How long a program that opens a folder is waited for: a viewer that is still running after that has been launched. */
	private static final int LAUNCH_WAIT_SECONDS = 3;


	private FileHelper(){}


	public static Path documentsDirectory(){
		final FileSystemView fileSystemView = FileSystemView.getFileSystemView();
		return fileSystemView.getDefaultDirectory()
			.toPath();
	}


	public static File loadFile(final String filename){
		if(filename == null)
			return null;

		File file = new File(filename);
		if(!file.exists()){
			//try loading from resources
			final URL fileURL = FileHelper.class.getResource(filename);
			if(fileURL != null)
				file = new File(fileURL.getPath());
		}
		return file;
	}


	//https://stackoverflow.com/questions/18004150/desktop-api-is-not-supported-on-the-current-platform
	@SuppressWarnings("UseOfProcessBuilder")
	public static boolean browse(File file) throws IOException, InterruptedException{
		if(!file.exists())
			return false;

		if(file.isFile())
			file = file.getParentFile();

		//try using Desktop first
		if(openWithDesktop(file))
			return true;

		//backup to system-specific
		ProcessBuilder builder = null;
		final String absolutePath = file.getAbsolutePath();
		if(SystemUtils.IS_OS_WINDOWS)
			builder = new ProcessBuilder("explorer", absolutePath);
		else if(SystemUtils.IS_OS_LINUX){
			if(runOSCommand(new ProcessBuilder("kde-open", absolutePath))
				|| runOSCommand(new ProcessBuilder("gnome-open", absolutePath))
				|| runOSCommand(new ProcessBuilder("xdg-open", absolutePath))
			)
				return true;
		}
		else if(SystemUtils.IS_OS_MAC)
			builder = new ProcessBuilder("open", absolutePath);
		else
			LOGGER.warn("Cannot issue command to browse {}, OS not recognized ({})", file.getName(), SystemUtils.OS_NAME);

		return (builder != null && runOSCommand(builder));
	}

	/** @return	Whether the desktop of the system opened the folder (no desktop, or a refusal: {@code false}). */
	private static boolean openWithDesktop(final File file){
		if(!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN))
			return false;

		try{
			Desktop.getDesktop().open(file);
			return true;
		}
		catch(final IOException | IllegalArgumentException e){
			LOGGER.error("Cannot open {}", file, e);
			return false;
		}
	}

	@SuppressWarnings("UseOfProcessBuilder")
	private static boolean runOSCommand(final ProcessBuilder builder) throws IOException, InterruptedException{
		if(builder == null)
			return false;

		final Process process = builder.start();
		//a program that is still running after a moment has been launched (a viewer that stays open ends when the user closes it: waiting
		//for it would block the caller for as long)
		if(!process.waitFor(LAUNCH_WAIT_SECONDS, TimeUnit.SECONDS))
			return true;

		//(explorer returns 1 even when it opened the folder)
		final int exitCode = process.exitValue();
		return (exitCode == 0 || (exitCode == 1 && "explorer".equalsIgnoreCase(builder.command().getFirst())));
	}


	/**
	 * Calculates the relative path of the target directory with respect to the base directory.
	 *
	 * @param baseDir	The base directory.
	 * @param targetDir	The target directory.
	 * @return	The relative path of the target directory with respect to the base directory.
	 */
	public static String getRelativePath(final Path baseDir, final String targetDir){
		final Path basePath = baseDir.toAbsolutePath().normalize();
		final Path targetPath = Paths.get(StringUtils.defaultString(targetDir))
			.toAbsolutePath()
			.normalize();
		final Path relativePath = basePath.relativize(targetPath);
		return relativePath.toString();
	}

	/**
	 * Calculates the target directory given a base directory and a relative path.
	 *
	 * @param baseDir	The base directory.
	 * @param relativeDir	The relative path.
	 * @return	The target directory.
	 */
	public static String getTargetPath(final Path baseDir, final String relativeDir){
		if(baseDir == null)
			return StringUtils.EMPTY;

		final Path basePath = baseDir.toAbsolutePath().normalize();
		final Path relativePath = Paths.get(relativeDir);
		final Path targetPath = basePath.resolve(relativePath).normalize();
		return targetPath.toString();
	}

	public static String getFilename(final String uri){
		return FilenameUtils.getBaseName(uri);
	}

}
