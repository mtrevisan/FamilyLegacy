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
package io.github.mtrevisan.familylegacy.ui.helpers;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;


/**
 * Opens an audio or a video file at a given time, with a player of the computer (no codec is embedded in the program). The platform
 * default player (through {@link Desktop}) has no way to be asked for a time, so the players that have one are looked for: VLC
 * ({@code --start-time}) and mpv ({@code --start}), in their usual places and on the {@code PATH}. If none is found the file is opened
 * with the default player, from the start, and the caller tells the user the time to go to.
 */
public final class MediaPlayerLauncher{

	private static final Logger LOGGER = LoggerFactory.getLogger(MediaPlayerLauncher.class);

	/** The usual places of the players that can start at a time (the ones of VLC first). */
	private static final String[] PLAYER_PATHS = {
		"C:\\Program Files\\VideoLAN\\VLC\\vlc.exe",
		"C:\\Program Files (x86)\\VideoLAN\\VLC\\vlc.exe",
		"/Applications/VLC.app/Contents/MacOS/VLC",
		"/usr/bin/vlc",
		"/usr/local/bin/vlc",
		"/snap/bin/vlc",
		"/usr/bin/mpv",
		"/usr/local/bin/mpv",
		"/opt/homebrew/bin/mpv"
	};
	private static final String[] PLAYER_NAMES = {"vlc", "vlc.exe", "mpv", "mpv.exe"};


	private MediaPlayerLauncher(){}


	/**
	 * @param player	The executable of a player (VLC or mpv, by its name).
	 * @param file	The file to play.
	 * @param seconds	The time to start from.
	 * @return	The command line that starts the player at the time, or {@code null} if the player is not one that can.
	 */
	public static List<String> command(final String player, final Path file, final double seconds){
		final String name = Path.of(player)
			.getFileName()
			.toString()
			.toLowerCase(Locale.ROOT);
		final String time = Long.toString(Math.max(0L, (long)Math.floor(seconds)));
		final List<String> command = new ArrayList<>(3);
		command.add(player);
		if(name.startsWith("vlc"))
			command.add("--start-time=" + time);
		else if(name.startsWith("mpv"))
			command.add("--start=" + time);
		else
			return null;
		command.add(file.toAbsolutePath().toString());
		return command;
	}

	/** @return	the executable of a player that can start at a time, or {@code null} if the computer has none that is known. */
	public static String findPlayer(){
		for(final String path : PLAYER_PATHS)
			if(Files.isRegularFile(Path.of(path)))
				return path;

		final String pathVariable = System.getenv("PATH");
		if(pathVariable != null)
			for(final String folder : StringUtils.split(pathVariable, File.pathSeparatorChar))
				for(final String name : PLAYER_NAMES)
					if(!folder.isBlank() && Files.isRegularFile(Path.of(folder, name)))
						return Path.of(folder, name).toString();
		return null;
	}

	/**
	 * Opens the file at a time.
	 *
	 * @param file	The audio or video file.
	 * @param seconds	The time to start from.
	 * @return	{@code true} if the file was opened at the time, {@code false} if it was opened (or could not be) from the start, with the default
	 * 	player: the caller tells the user the time to go to.
	 */
	@SuppressWarnings("UseOfProcessBuilder")
	public static boolean open(final Path file, final double seconds){
		final String player = findPlayer();
		if(player != null){
			final List<String> command = command(player, file, seconds);
			if(command != null){
				try{
					new ProcessBuilder(command).start();
					return true;
				}
				catch(final IOException ioe){
					LOGGER.warn("Cannot start {} at {} seconds", player, seconds, ioe);
				}
			}
		}

		if(Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)){
			try{
				Desktop.getDesktop()
					.open(file.toFile());
			}
			catch(final IOException | IllegalArgumentException ioe){
				LOGGER.warn("Cannot open {}", file, ioe);
			}
		}
		return false;
	}

}
