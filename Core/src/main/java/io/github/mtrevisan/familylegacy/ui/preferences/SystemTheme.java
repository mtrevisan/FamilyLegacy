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
package io.github.mtrevisan.familylegacy.ui.preferences;

import org.apache.commons.lang3.StringUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;


/** Tells whether the operating system is set to the dark theme (it is not if it cannot be told). */
final class SystemTheme{

	private static final String WINDOWS_KEY = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize";
	private static final String WINDOWS_VALUE = "AppsUseLightTheme";
	private static final long TIMEOUT_SECONDS = 3;


	private SystemTheme(){}


	static boolean isDark(){
		final String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		if(os.contains("win"))
			return isWindowsDark(run("reg", "query", WINDOWS_KEY, "/v", WINDOWS_VALUE));
		if(os.contains("mac"))
			return isMacDark(run("defaults", "read", "-g", "AppleInterfaceStyle"));
		return isGnomeDark(run("gsettings", "get", "org.gnome.desktop.interface", "color-scheme"));
	}

	/** @param output	What {@code reg query} prints: the line {@code AppsUseLightTheme    REG_DWORD    0x0} (0: dark). */
	static boolean isWindowsDark(final String output){
		if(output == null)
			return false;

		for(final String line : (Iterable<String>)output.lines()::iterator)
			if(line.contains(WINDOWS_VALUE)){
				final String[] parts = StringUtils.split(line);
				return "0x0".equalsIgnoreCase(parts[parts.length - 1]);
			}
		return false;
	}

	/** @param output	What {@code defaults read -g AppleInterfaceStyle} prints: {@code Dark} (nothing, with an error, if light). */
	static boolean isMacDark(final String output){
		return (output != null && output.trim().equalsIgnoreCase("Dark"));
	}

	/** @param output	What {@code gsettings get ... color-scheme} prints: {@code 'prefer-dark'}. */
	static boolean isGnomeDark(final String output){
		return (output != null && output.contains("dark"));
	}

	private static String run(final String... command){
		try{
			//(the error output is thrown away, so that a full pipe cannot block the process)
			final Process process = new ProcessBuilder(command)
				.redirectError(ProcessBuilder.Redirect.DISCARD)
				.start();
			process.getOutputStream()
				.close();
			//the output is read on another thread: reading it here would block until the process ends, and the timeout would never apply
			final CompletableFuture<String> reader = CompletableFuture.supplyAsync(() -> {
				try{
					return new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
				}
				catch(final IOException ignored){
					return null;
				}
			});
			if(!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)){
				process.destroyForcibly();
				return null;
			}
			return reader.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
		}
		catch(final IOException | ExecutionException | TimeoutException ignored){
			return null;
		}
		catch(final InterruptedException ignored){
			Thread.currentThread()
				.interrupt();
			return null;
		}
	}

}
