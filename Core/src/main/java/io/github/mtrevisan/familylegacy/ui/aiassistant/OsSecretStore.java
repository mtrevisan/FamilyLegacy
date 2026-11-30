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
package io.github.mtrevisan.familylegacy.ui.aiassistant;

import io.github.mtrevisan.familylegacy.preferences.AppPreferences;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;


/**
 * The secure store of the operating system, reached with the commands it has (the application does not link any native library):
 * <ul>
 * 	<li>Windows: the secret is encrypted for the user of the machine (DPAPI, through PowerShell) and the encrypted text is kept in the
 * 	preferences: another user, or another computer, cannot read it. The secret goes to the command by the environment, not by its arguments;</li>
 * 	<li>macOS: the Keychain, with {@code security};</li>
 * 	<li>Linux: the keyring, with {@code secret-tool} (if it is installed).</li>
 * </ul>
 * Where there is none the store says it is not available and the key is asked for in every session.
 */
public final class OsSecretStore implements SecretStore{

	private static final Logger LOGGER = LoggerFactory.getLogger(OsSecretStore.class);

	static final String SERVICE = "FamilyLegacy";
	private static final String PREFERENCE_PREFIX = "secret.";
	private static final long TIMEOUT_SECONDS = 20L;
	private static final String ENVIRONMENT_SECRET = "FLEF_SECRET";
	private static final String ENVIRONMENT_BLOB = "FLEF_BLOB";
	private static final String POWERSHELL_PROTECT = "ConvertTo-SecureString -String $env:" + ENVIRONMENT_SECRET
		+ " -AsPlainText -Force | ConvertFrom-SecureString";
	private static final String POWERSHELL_UNPROTECT = "$s = ConvertTo-SecureString $env:" + ENVIRONMENT_BLOB
		+ "; [System.Runtime.InteropServices.Marshal]::PtrToStringBSTR([System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($s))";


	/** The system the store works on. */
	enum Kind{WINDOWS, MACOS, LINUX, NONE}

	/** What a command answered. */
	record Result(int exitCode, String output){}

	/** How a command is run (the tests do not run any). */
	@FunctionalInterface
	interface Runner{

		Result run(List<String> command, String input, Map<String, String> environment) throws IOException;

	}

	/** Where the encrypted text of Windows is kept. */
	interface Blobs{

		String get(String key);

		void set(String key, String value);

		void remove(String key);

	}


	private final Kind kind;
	private final Runner runner;
	private final Blobs blobs;


	OsSecretStore(final Kind kind, final Runner runner, final Blobs blobs){
		this.kind = kind;
		this.runner = runner;
		this.blobs = blobs;
	}

	/** @return	The store of this system. */
	public static OsSecretStore system(){
		final String os = System.getProperty("os.name", StringUtils.EMPTY).toLowerCase(Locale.ROOT);
		final Kind kind = (os.contains("win")? Kind.WINDOWS: (os.contains("mac")? Kind.MACOS: (os.contains("nux") || os.contains("nix")? Kind.LINUX: Kind.NONE)));
		return new OsSecretStore(kind, OsSecretStore::runProcess, new Blobs(){
			@Override
			public String get(final String key){
				return AppPreferences.getInstance().stringValue(PREFERENCE_PREFIX + key, StringUtils.EMPTY);
			}

			@Override
			public void set(final String key, final String value){
				AppPreferences.getInstance().setStringValue(PREFERENCE_PREFIX + key, value);
			}

			@Override
			public void remove(final String key){
				AppPreferences.getInstance().setStringValue(PREFERENCE_PREFIX + key, StringUtils.EMPTY);
			}
		});
	}


	@Override
	public boolean isAvailable(){
		return (kind != Kind.NONE);
	}

	@Override
	public Optional<String> get(final String name){
		check(name);
		try{
			return switch(kind){
				case WINDOWS -> {
					final String blob = blobs.get(name);
					if(StringUtils.isBlank(blob))
						yield Optional.empty();

					final Result result = runner.run(powershell(POWERSHELL_UNPROTECT), null, Map.of(ENVIRONMENT_BLOB, blob));
					yield (result.exitCode() == 0 && !result.output().isBlank()? Optional.of(result.output().strip()): Optional.empty());
				}
				case MACOS -> fromCommand(List.of("security", "find-generic-password", "-s", SERVICE, "-a", name, "-w"));
				case LINUX -> fromCommand(List.of("secret-tool", "lookup", "service", SERVICE, "account", name));
				case NONE -> Optional.empty();
			};
		}
		catch(final IOException e){
			LOGGER.warn("Cannot read the secret {} from the secure store: {}", name, e.toString());
			return Optional.empty();
		}
	}

	private Optional<String> fromCommand(final List<String> command) throws IOException{
		final Result result = runner.run(command, null, Map.of());
		return (result.exitCode() == 0 && !result.output().isBlank()? Optional.of(result.output().strip()): Optional.empty());
	}

	@Override
	public void put(final String name, final String secret) throws IOException{
		check(name);
		if(StringUtils.isBlank(secret))
			throw new IOException("There is nothing to keep");

		switch(kind){
			case WINDOWS -> {
				final Result result = runner.run(powershell(POWERSHELL_PROTECT), null, Map.of(ENVIRONMENT_SECRET, secret));
				if(result.exitCode() != 0 || result.output().isBlank())
					throw new IOException("The system could not protect the key");
				blobs.set(name, result.output().strip());
			}
			//the Keychain takes the secret as an argument: it is on the command line for an instant, and only of this user's processes
			case MACOS -> require(runner.run(List.of("security", "add-generic-password", "-U", "-s", SERVICE, "-a", name, "-w", secret), null, Map.of()));
			case LINUX -> require(runner.run(List.of("secret-tool", "store", "--label=" + SERVICE, "service", SERVICE, "account", name), secret, Map.of()));
			case NONE -> throw new IOException("This system has no secure store");
		}
	}

	private static void require(final Result result) throws IOException{
		if(result.exitCode() != 0)
			throw new IOException("The system could not keep the key");
	}

	@Override
	public void remove(final String name){
		check(name);
		try{
			switch(kind){
				case WINDOWS -> blobs.remove(name);
				case MACOS -> runner.run(List.of("security", "delete-generic-password", "-s", SERVICE, "-a", name), null, Map.of());
				case LINUX -> runner.run(List.of("secret-tool", "clear", "service", SERVICE, "account", name), null, Map.of());
				case NONE -> {}
			}
		}
		catch(final IOException e){
			LOGGER.warn("Cannot forget the secret {}: {}", name, e.toString());
		}
	}


	private static List<String> powershell(final String script){
		return List.of("powershell", "-NoProfile", "-NonInteractive", "-Command", script);
	}

	/** The name goes to commands: only the characters that cannot mean anything to a shell. */
	private static void check(final String name){
		if(StringUtils.isBlank(name) || !name.chars().allMatch(c -> Character.isLetterOrDigit(c) || c == '-' || c == '_' || c == '.'))
			throw new IllegalArgumentException("Not a name of a secret: " + name);
	}

	private static Result runProcess(final List<String> command, final String input, final Map<String, String> environment) throws IOException{
		final ProcessBuilder builder = new ProcessBuilder(command)
			.redirectErrorStream(false);
		builder.environment().putAll(environment);
		final Process process = builder.start();
		try{
			try(final OutputStream out = process.getOutputStream()){
				if(input != null)
					out.write(input.getBytes(StandardCharsets.UTF_8));
			}
			final String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
			if(!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)){
				process.destroyForcibly();
				throw new IOException("The command did not end");
			}
			return new Result(process.exitValue(), output);
		}
		catch(final InterruptedException e){
			Thread.currentThread().interrupt();
			process.destroyForcibly();
			throw new IOException("Interrupted", e);
		}
	}

}
