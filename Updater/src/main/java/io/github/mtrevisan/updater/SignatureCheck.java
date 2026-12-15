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
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;


/** Tells whether the digital signature (Authenticode) of a downloaded installer is good. Injectable, so that tests need no PowerShell. */
@FunctionalInterface
public interface SignatureCheck{

	/** How the signature of an installer was judged. */
	enum Kind{
		/** The file is signed and the signature is valid and trusted. */
		VALID,
		/** The file is not signed: the user must decide. */
		NOT_SIGNED,
		/** The signature could not be checked (no PowerShell, timeout...): the user must decide. */
		UNVERIFIABLE,
		/** The signature is bad (hash mismatch, not trusted, invalid...): the installer must not be run. */
		REJECTED,
		/** There is nothing to check (not Windows, or not an {@code .exe} or {@code .msi}). */
		NOT_APPLICABLE
	}


	/**
	 * @param kind	The judgement.
	 * @param detail	What the checker said (the status of PowerShell, or the reason it could not check); may be empty.
	 */
	record Verdict(Kind kind, String detail){}


	/**
	 * @param installer	The downloaded installer.
	 * @return	The verdict (never {@code null}).
	 * @throws IOException	If the check could not be done.
	 */
	Verdict check(Path installer) throws IOException;


	/** @return	The check of the system: Authenticode through PowerShell on Windows, for an {@code .exe} or {@code .msi}; nothing elsewhere. */
	static SignatureCheck application(){
		return SignatureCheck::authenticode;
	}

	/** Runs {@code Get-AuthenticodeSignature}; the path goes through the environment, never inside the text of the command. */
	private static Verdict authenticode(final Path installer) throws IOException{
		final String lower = installer.getFileName().toString().toLowerCase(Locale.ROOT);
		if(!InstallerLauncher.isSupportedPlatform() || !(lower.endsWith(".exe") || lower.endsWith(".msi")))
			return new Verdict(Kind.NOT_APPLICABLE, "");

		final ProcessBuilder builder = new ProcessBuilder(List.of("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass",
			"-Command", "(Get-AuthenticodeSignature -LiteralPath $env:FAMILYLEGACY_INSTALLER).Status"));
		final Map<String, String> environment = builder.environment();
		environment.put("FAMILYLEGACY_INSTALLER", installer.toAbsolutePath().toString());
		builder.redirectErrorStream(true);
		final Process process = builder.start();
		try{
			process.getOutputStream().close();
			if(!process.waitFor(60, TimeUnit.SECONDS)){
				process.destroyForcibly();
				throw new IOException("PowerShell did not answer in time");
			}
			final String status = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
			return fromStatus(status);
		}
		catch(final InterruptedException e){
			process.destroyForcibly();
			Thread.currentThread().interrupt();
			throw new IOException("Interrupted while checking the signature", e);
		}
	}

	/** @return	The verdict for the {@code Status} that {@code Get-AuthenticodeSignature} prints. */
	static Verdict fromStatus(final String status){
		if("Valid".equalsIgnoreCase(status))
			return new Verdict(Kind.VALID, status);
		if("NotSigned".equalsIgnoreCase(status))
			return new Verdict(Kind.NOT_SIGNED, status);
		if(status.isEmpty())
			return new Verdict(Kind.UNVERIFIABLE, "no answer");
		//(HashMismatch, NotTrusted, UnknownError, Incompatible, NotSupportedFileFormat, or anything else: not good)
		return new Verdict(Kind.REJECTED, status);
	}

}
