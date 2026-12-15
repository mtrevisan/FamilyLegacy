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
package io.github.mtrevisan.updater;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;


/**
 * Knows which installers of a release run on this system, and starts one.
 * <p>
 * Only Windows is supported (the releases carry the {@code .exe} built by jpackage, or an {@code .msi}); elsewhere the application
 * sends the user to the page of the release.
 * </p>
 */
public final class InstallerLauncher{

	private InstallerLauncher(){}


	/** @return	Whether an installer can be run by the application on this system. */
	public static boolean isSupportedPlatform(){
		return isWindows(System.getProperty("os.name", ""));
	}

	static boolean isWindows(final String osName){
		return osName.toLowerCase(Locale.ROOT).startsWith("windows");
	}

	/**
	 * @param fileName	The name of an asset of a release.
	 * @return	How much the asset is preferred as the installer for this system (0 is the best), or -1 if it is not one.
	 */
	public static int installerRank(final String fileName){
		return installerRank(fileName, isSupportedPlatform());
	}

	static int installerRank(final String fileName, final boolean windows){
		if(!windows)
			return -1;

		final String lower = fileName.toLowerCase(Locale.ROOT);
		if(lower.endsWith(".exe"))
			return 0;
		if(lower.endsWith(".msi"))
			return 1;
		return -1;
	}

	/**
	 * @param installer	The downloaded installer.
	 * @return	The command line that runs it.
	 */
	static List<String> command(final Path installer){
		final String path = installer.toAbsolutePath().toString();
		if(path.toLowerCase(Locale.ROOT).endsWith(".msi"))
			return List.of("msiexec", "/i", path);
		//(an installer that asks for administrator rights cannot be started by CreateProcess, error 740: the shell can, with the UAC prompt)
		return List.of("rundll32", "url.dll,FileProtocolHandler", path);
	}

	/** The installer on the disk is not the one that was verified. */
	public static final class InstallerChangedException extends IOException{

		public InstallerChangedException(){
			super("The installer changed after it was verified");
		}

	}


	/**
	 * Judges the digital signature of the installer (on Windows, for an {@code .exe} or {@code .msi}). A check that cannot be done is
	 * {@link SignatureCheck.Kind#UNVERIFIABLE}, not an error.
	 *
	 * @param installer	The downloaded installer.
	 * @param check	How to check the signature.
	 * @return	The verdict: the caller blocks on {@link SignatureCheck.Kind#REJECTED} and asks the user on
	 * 	{@link SignatureCheck.Kind#NOT_SIGNED} and {@link SignatureCheck.Kind#UNVERIFIABLE}.
	 */
	public static SignatureCheck.Verdict checkSignature(final Path installer, final SignatureCheck check){
		try{
			return check.check(installer);
		}
		catch(final IOException | RuntimeException e){
			return new SignatureCheck.Verdict(SignatureCheck.Kind.UNVERIFIABLE, String.valueOf(e.getMessage()));
		}
	}

	/**
	 * @param file	A file.
	 * @return	Its SHA-256, in hexadecimal lower case.
	 * @throws IOException	If it cannot be read.
	 */
	public static String sha256Of(final Path file) throws IOException{
		final MessageDigest digest;
		try{
			digest = MessageDigest.getInstance("SHA-256");
		}
		catch(final NoSuchAlgorithmException e){
			//(every Java platform has it)
			throw new IllegalStateException(e);
		}
		try(final InputStream in = Files.newInputStream(file)){
			final byte[] buffer = new byte[64 * 1024];
			int read;
			while((read = in.read(buffer)) >= 0)
				digest.update(buffer, 0, read);
		}
		return HexFormat.of().formatHex(digest.digest());
	}

	/**
	 * Starts the installer; it goes on after the application ends. Right before starting it, the file is hashed again and compared with
	 * the SHA-256 that was verified when it was downloaded: whatever replaced it in the meantime (the user took time to answer) is refused.
	 *
	 * @param installer	The downloaded installer.
	 * @param verifiedSha256	The SHA-256 the installer had when it was verified.
	 * @throws InstallerChangedException	If the file is no longer the verified one.
	 * @throws IOException	If the installer cannot be read or started.
	 */
	public static void launch(final Path installer, final String verifiedSha256) throws IOException{
		launch(installer, verifiedSha256, path -> {
			try{
				new ProcessBuilder(command(path))
					.redirectErrorStream(true)
					.redirectOutput(ProcessBuilder.Redirect.DISCARD)
					.start();
			}
			catch(final IOException e){
				throw new java.io.UncheckedIOException(e);
			}
		});
	}

	static void launch(final Path installer, final String verifiedSha256, final Consumer<Path> starter) throws IOException{
		if(verifiedSha256 == null || !verifiedSha256.equalsIgnoreCase(sha256Of(installer)))
			throw new InstallerChangedException();

		try{
			starter.accept(installer);
		}
		catch(final java.io.UncheckedIOException e){
			throw e.getCause();
		}
	}

}
