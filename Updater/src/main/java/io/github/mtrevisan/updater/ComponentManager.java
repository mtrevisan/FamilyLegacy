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
import java.io.OutputStream;
import java.net.URI;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;


/**
 * Lists the optional components of the catalog with what is installed, and installs them: the file is downloaded, checked against its
 * SHA-256 and put in the folder of its target (a {@code .zip} is unpacked, only plain files of the kinds the target accepts; nothing is
 * written outside the folder).
 * <p>
 * What the application installs is remembered (with the SHA-256 of the file and the names of the files it put in the folder, as
 * {@code sha256;name;name...}; a value that is only the SHA-256 is still read) in {@code components.properties}, beside the folders of the
 * targets, so that a new file in the release is told as an update. A single file that is already in the folder, and that the registry does not
 * know, is told by its SHA-256 (computed once and remembered in memory by path, size and modification time, so a listing never hashes the
 * same file twice); {@link #list(String)} only reads. {@link #adopt(List)} is the explicit step that writes it in the registry (best effort,
 * tried once for each component and logged when it fails).
 * </p>
 * <p>
 * Trust: the SHA-256 of a file comes from the same release (or catalog) the file is downloaded from. It protects against a corrupted or
 * truncated download, not against a compromised release or catalog, whose attacker can replace the file and its checksum together. A
 * component of the catalog that points to another site than GitHub is ignored for plugins, which are code.
 * </p>
 */
public final class ComponentManager{

	/** Where the components that the application installed are remembered, beside the folders of the targets. */
	public static final String REGISTRY = "components.properties";

	/** What a target accepts, by extension (lower case). */
	private static final Map<String, Set<String>> ACCEPTED = Map.of(
		"fonts", Set.of("ttf", "otf", "ttc", "txt"),
		"plugins", Set.of("jar", "txt"));
	private static final System.Logger LOGGER = System.getLogger(ComponentManager.class.getName());
	private static final long LEFTOVER_AGE_MILLIS = 60L * 60 * 1000;
	private static final int MAX_FILES = 200;
	private static final long MAX_UNPACKED_BYTES = 512L * 1024 * 1024;
	private static final char FILES_SEPARATOR = ';';
	/** Escapes, in a recorded name, the separator and itself (a plain file name never has a backslash: the registries of older versions are unaffected). */
	private static final char FILES_ESCAPE = '\\';
	/** The folder, in the staging one, that keeps the files that are replaced (a name that no entry can have: names do not start with a dot). */
	private static final String BACKUP = ".backup";


	/** What can be done with a component. */
	public enum State{
		/** It is not installed, and can be. */
		AVAILABLE,
		/** It is installed, and is the one of the catalog (or the catalog cannot tell). */
		INSTALLED,
		/** It is installed, but the catalog has a newer file. */
		OUTDATED,
		/** It cannot be installed: the file is not published, has no SHA-256, or the target folder is unknown. */
		UNAVAILABLE
	}


	/**
	 * A component with what is known about it.
	 *
	 * @param component	The component.
	 * @param asset	The file to download, with its SHA-256; {@code null} if it is not published.
	 * @param directory	The folder it goes in; {@code null} if the application cannot tell where it is.
	 * @param state	What can be done.
	 */
	public record Entry(Component component, ReleaseAsset asset, Path directory, State state){

		/** @return	Whether {@link ComponentManager#install} can be called. */
		public boolean canInstall(){
			return (state == State.AVAILABLE || state == State.OUTDATED);
		}

		/** @return	Whether {@link ComponentManager#uninstall} can be called: it is installed and is a single file (not an unpacked zip). */
		public boolean canUninstall(){
			return ((state == State.INSTALLED || state == State.OUTDATED) && directory != null && !removableFiles(component).isEmpty());
		}

	}


	private final GitHubReleases releases;
	private final Transport transport;
	private final Map<String, Path> directories;
	private final URI catalogUrl;
	/** The SHA-256 of the installed files, by path, valid while the size and the modification time are the same. */
	private final Map<Path, Hashed> hashes = new ConcurrentHashMap<>();
	/** The registry entries whose adoption was tried ({@code registry|key}): a failure is not retried (nor the file hashed again). */
	private final Set<String> adoptionTried = ConcurrentHashMap.newKeySet();


	private record Hashed(long size, long modified, String sha256){}


	/**
	 * @param releases	The releases of the application.
	 * @param transport	How to read from the network.
	 * @param directories	The folder of each target ({@link ComponentCatalog#TARGETS}); a target that is missing, or whose value is {@code null},
	 * 	cannot be installed.
	 * @param catalogUrl	Where the catalog is.
	 */
	public ComponentManager(final GitHubReleases releases, final Transport transport, final Map<String, Path> directories, final URI catalogUrl){
		this.releases = releases;
		this.transport = transport;
		this.directories = new HashMap<>(directories);
		this.catalogUrl = catalogUrl;
	}

	/** @return	The manager of the application: its catalog and releases, from the network. */
	public static ComponentManager application(final Map<String, Path> directories){
		return new ComponentManager(GitHubReleases.application(), Transport.http(), directories, ComponentCatalog.DEFAULT_URL);
	}

	/**
	 * Deletes what a process killed in the middle of a download or an installation leaves in the folders of the components: the
	 * {@code .staging-*} files and folders, the {@code .registry-*.part} and {@code installer-*.part} files. Only the ones that are not
	 * touched for an hour are taken, so that what another running instance is writing is left alone.
	 */
	void sweepLeftovers(){
		final long limit = System.currentTimeMillis() - LEFTOVER_AGE_MILLIS;
		for(final Path directory : directories.values()){
			if(directory == null || !Files.isDirectory(directory))
				continue;

			try(final Stream<Path> children = Files.list(directory)){
				for(final Path child : children.toList()){
					final String name = child.getFileName().toString();
					if((name.startsWith(".staging-") || name.startsWith(".registry-") && name.endsWith(".part")
							|| name.startsWith("installer-") && name.endsWith(".part")) && Files.getLastModifiedTime(child).toMillis() < limit)
						deleteTree(child);
				}
			}
			catch(final IOException ignored){
				//(a leftover is harmless: the next listing tries again)
			}
		}
	}

	/**
	 * Lists the components; it only reads (it hashes an installed file that the registry does not know, once for each version of the file,
	 * but writes nothing: see {@link #adopt(List)}).
	 *
	 * @param applicationVersion	The version of the application: the components that need a newer one are left out; may be {@code null}.
	 * @return	The components of the catalog.
	 * @throws IOException	If the catalog cannot be read.
	 */
	public List<Entry> list(final String applicationVersion) throws IOException{
		sweepLeftovers();

		final ComponentCatalog catalog = ComponentCatalog.read(transport, catalogUrl);
		final Optional<Version> current = (applicationVersion != null? Version.parse(applicationVersion): Optional.empty());

		//(one request for each release, not for each component)
		final Map<String, Optional<GitHubReleases.Assets>> assetsByRelease = new HashMap<>();
		final Map<Path, Properties> registries = new HashMap<>();
		final List<Entry> entries = new ArrayList<>();
		for(final Component component : catalog.components()){
			if(!isUsable(component, current))
				continue;

			final Path directory = directories.get(component.target());
			final ReleaseAsset asset = resolve(component, assetsByRelease);
			entries.add(new Entry(component, asset, directory, stateOf(component, asset, directory, registries)));
		}
		return entries;
	}

	private static boolean isUsable(final Component component, final Optional<Version> current){
		if(component.minVersion() == null || current.isEmpty())
			return true;

		final Optional<Version> minimum = Version.parse(component.minVersion());
		return (minimum.isEmpty() || current.get().compareTo(minimum.get()) >= 0);
	}

	private ReleaseAsset resolve(final Component component, final Map<String, Optional<GitHubReleases.Assets>> assetsByRelease){
		if(component.url() != null)
			return new ReleaseAsset(ComponentCatalog.fileName(component.url()), component.url(), component.size(), component.sha256());

		final Optional<GitHubReleases.Assets> assets = assetsByRelease.computeIfAbsent(component.release(), release -> {
			try{
				return (Component.LATEST.equals(release)? releases.latestAssets(): releases.assetsOf(release));
			}
			catch(final IOException ignored){
				//GitHub cannot be reached for this release: its components are not available now
				return Optional.empty();
			}
		});
		return assets.flatMap(a -> a.find(component.asset()))
			.orElse(null);
	}

	private State stateOf(final Component component, final ReleaseAsset asset, final Path directory, final Map<Path, Properties> registries){
		if(directory == null)
			return State.UNAVAILABLE;

		final Properties registry = registries.computeIfAbsent(registryFile(directory), ComponentManager::readRegistry);
		final String value = registry.getProperty(key(component));
		String installedSha = shaOf(value);
		final List<String> recorded = filesOf(value);
		//(what the application recorded as installed, or else what the catalog says)
		final List<String> expected = (!recorded.isEmpty()? recorded: component.files());
		boolean filesPresent = !expected.isEmpty();
		for(final String file : expected)
			filesPresent &= Files.isRegularFile(directory.resolve(file));

		if(installedSha == null && (filesPresent || expected.isEmpty()))
			installedSha = hashOfSingleFile(component, directory);

		final boolean installed = (installedSha != null? (expected.isEmpty() || filesPresent): filesPresent);
		if(!installed)
			return (asset != null && asset.isDownloadable()? State.AVAILABLE: State.UNAVAILABLE);
		if(installedSha != null && asset != null && asset.sha256() != null && !installedSha.equalsIgnoreCase(asset.sha256()))
			return State.OUTDATED;
		return State.INSTALLED;
	}

	/**
	 * A single file of the component that is in the folder but not in the registry (installed by hand, or by an older version of the
	 * application): its SHA-256 is computed, without writing anything.
	 *
	 * @return	The SHA-256; {@code null} if the component is a zip (nothing can tell which version it is) or the file cannot be read.
	 */
	private String hashOfSingleFile(final Component component, final Path directory){
		final List<String> single = removableFiles(component);
		if(single.isEmpty())
			return null;

		final Path file = directory.resolve(single.getFirst());
		if(!Files.isRegularFile(file))
			return null;

		try{
			final long size = Files.size(file);
			final long modified = Files.getLastModifiedTime(file).toMillis();
			final Path key = file.toAbsolutePath().normalize();
			final Hashed known = hashes.get(key);
			if(known != null && known.size() == size && known.modified() == modified)
				return known.sha256();

			final String sha256 = sha256Of(file);
			hashes.put(key, new Hashed(size, modified, sha256));
			return sha256;
		}
		catch(final IOException ignored){
			return null;
		}
	}

	/**
	 * Writes in the registry the installed single files that it does not know (installed by hand, or by an older version of the
	 * application), so that they are told as an update when the release has another. Best effort: it is tried once for each component
	 * while the manager lives, a failure is logged and neither stops the others nor makes a file be hashed again.
	 *
	 * @param entries	The components, as {@link #list(String)} gives them.
	 */
	public void adopt(final List<Entry> entries){
		final Map<Path, Properties> registries = new HashMap<>();
		for(final Entry entry : entries){
			final Path directory = entry.directory();
			if(directory == null || entry.state() != State.INSTALLED && entry.state() != State.OUTDATED)
				continue;

			final Path registryFile = registryFile(directory);
			final String key = key(entry.component());
			if(registries.computeIfAbsent(registryFile, ComponentManager::readRegistry).getProperty(key) != null
					|| !adoptionTried.add(registryFile + "|" + key))
				continue;

			final String sha256 = hashOfSingleFile(entry.component(), directory);
			if(sha256 == null)
				continue;

			try{
				remember(directory, key, sha256, removableFiles(entry.component()));
			}
			catch(final IOException e){
				LOGGER.log(System.Logger.Level.WARNING, "The component " + key + " cannot be written in the registry " + registryFile + ": "
					+ e.getMessage());
			}
		}
	}

	private static String sha256Of(final Path file) throws IOException{
		try(final InputStream in = Files.newInputStream(file)){
			final MessageDigest digest = newDigest();
			final byte[] buffer = new byte[64 * 1024];
			int read;
			while((read = in.read(buffer)) >= 0)
				digest.update(buffer, 0, read);
			return HexFormat.of().formatHex(digest.digest());
		}
	}

	private static MessageDigest newDigest(){
		try{
			return MessageDigest.getInstance("SHA-256");
		}
		catch(final NoSuchAlgorithmException e){
			//(every Java platform has it)
			throw new IllegalStateException(e);
		}
	}

	/** @return	The SHA-256 of a registry value ({@code sha256} or {@code sha256;name;name}); {@code null} if there is none. */
	private static String shaOf(final String value){
		if(value == null)
			return null;

		final int separator = value.indexOf(FILES_SEPARATOR);
		final String sha256 = (separator >= 0? value.substring(0, separator): value).strip();
		return (!sha256.isEmpty()? sha256: null);
	}

	/** @return	The file names of a registry value; empty for the values written by older versions. */
	static List<String> filesOf(final String value){
		final List<String> names = new ArrayList<>();
		if(value == null)
			return names;

		//(the first field is the SHA-256, that has no separator or escape in it)
		int start = value.indexOf(FILES_SEPARATOR);
		while(start >= 0){
			final StringBuilder name = new StringBuilder();
			int end = start + 1;
			while(end < value.length() && value.charAt(end) != FILES_SEPARATOR){
				char c = value.charAt(end);
				if(c == FILES_ESCAPE && end + 1 < value.length()){
					end ++;
					c = value.charAt(end);
				}
				name.append(c);
				end ++;
			}
			final String text = name.toString()
				.strip();
			if(ComponentCatalog.isPlainFileName(text))
				names.add(text);
			start = (end < value.length()? end: -1);
		}
		return names;
	}

	/** @return	The registry value: the SHA-256 and the names of the files, each with the separator and the escape character escaped. */
	static String entryValue(final String sha256, final List<String> names){
		final StringBuilder value = new StringBuilder(sha256);
		for(final String name : names){
			value.append(FILES_SEPARATOR);
			for(int i = 0; i < name.length(); i ++){
				final char c = name.charAt(i);
				if(c == FILES_SEPARATOR || c == FILES_ESCAPE)
					value.append(FILES_ESCAPE);
				value.append(c);
			}
		}
		return value.toString();
	}


	/**
	 * @param all	The components of the catalog, as {@link #list(String)} gives them.
	 * @param selected	The components to install.
	 * @return	The selected ones, each preceded by the ones it requires that are not installed yet (without duplicates): the order to install them in.
	 */
	public static List<Entry> withRequirements(final List<Entry> all, final List<Entry> selected){
		final List<Entry> result = new ArrayList<>();
		for(final Entry entry : selected)
			addWithRequirements(all, entry, result, 0);
		return result;
	}

	private static void addWithRequirements(final List<Entry> all, final Entry entry, final List<Entry> result, final int depth){
		if(result.contains(entry) || depth > all.size())
			return;

		for(final String id : entry.component().requires())
			for(final Entry other : all)
				if(other.component().id().equals(id) && other.component().target().equals(entry.component().target()) && other.canInstall())
					addWithRequirements(all, other, result, depth + 1);
		result.add(entry);
	}

	/**
	 * @param all	The components of the catalog, as {@link #list(String)} gives them.
	 * @param selected	The components to uninstall.
	 * @return	The selected ones, each preceded by the installed ones that require it (without duplicates): the order to uninstall them in.
	 */
	public static List<Entry> withDependents(final List<Entry> all, final List<Entry> selected){
		final List<Entry> result = new ArrayList<>();
		for(final Entry entry : selected)
			addWithDependents(all, entry, result, 0);
		return result;
	}

	private static void addWithDependents(final List<Entry> all, final Entry entry, final List<Entry> result, final int depth){
		if(result.contains(entry) || depth > all.size())
			return;

		for(final Entry other : all)
			if(other.component().requires().contains(entry.component().id()) && other.component().target().equals(entry.component().target())
					&& other.canUninstall())
				addWithDependents(all, other, result, depth + 1);
		result.add(entry);
	}

	/**
	 * Downloads the component and installs it.
	 *
	 * @param entry	A component that {@link Entry#canInstall() can be installed}.
	 * @param progress	Told how far the download is (called from this thread); may be {@code null}.
	 * @param cancelled	Tells whether to give up; may be {@code null}.
	 * @throws InstallerDownloader.DownloadCancelledException	If {@code cancelled} says so.
	 * @throws IOException	If the download fails, the file is not the published one, or it cannot be written.
	 */
	public void install(final Entry entry, final InstallerDownloader.Progress progress, final BooleanSupplier cancelled) throws IOException{
		if(!entry.canInstall() || entry.asset() == null || entry.directory() == null)
			throw new IOException("The component " + entry.component().id() + " cannot be installed");

		final Component component = entry.component();
		final ReleaseAsset asset = entry.asset();
		final Path directory = entry.directory();
		final Set<String> accepted = ACCEPTED.get(component.target());

		final Path temporary = Files.createTempDirectory("familylegacy-component");
		try{
			final Path file = new InstallerDownloader(transport).download(asset, temporary, progress, cancelled);
			final List<String> names;
			if(asset.name().toLowerCase(Locale.ROOT).endsWith(".zip"))
				names = unpack(file, directory, accepted, asset.name());
			else
				names = copy(file, directory, accepted);
			remember(directory, key(component), asset.sha256(), names);
		}
		finally{
			deleteTree(temporary);
		}
	}

	/**
	 * Removes the file of an installed component and forgets it.
	 *
	 * @param entry	A component that {@link Entry#canUninstall() can be uninstalled}.
	 * @throws IOException	If the file cannot be deleted (on Windows, for instance, a plugin that is loaded cannot: the application must be closed).
	 */
	public void uninstall(final Entry entry) throws IOException{
		if(!entry.canUninstall())
			throw new IOException("The component " + entry.component().id() + " cannot be uninstalled");

		final Path directory = entry.directory();
		for(final String name : removableFiles(entry.component())){
			final Path file = directory.resolve(name).normalize();
			//(the names are plain, but the check costs nothing)
			if(!directory.normalize().equals(file.getParent()))
				throw new IOException("Unexpected file: " + name);

			Files.deleteIfExists(file);
		}
		forget(directory, key(entry.component()));
	}

	/** @return	The file the component put in its folder, if it is a single one (empty for a zip, that is unpacked into many). */
	private static List<String> removableFiles(final Component component){
		final String name = (component.asset() != null? component.asset(): (component.url() != null? ComponentCatalog.fileName(component.url()): null));
		if(name == null || name.toLowerCase(Locale.ROOT).endsWith(".zip"))
			return List.of();

		return List.of(name);
	}

	private static List<String> copy(final Path file, final Path directory, final Set<String> accepted) throws IOException{
		final String name = file.getFileName().toString();
		if(!isAccepted(name, accepted))
			throw new IOException("Unexpected file: " + name);

		Files.createDirectories(directory);
		final Path staging = Files.createTempFile(directory, ".staging-", ".part");
		try{
			Files.copy(file, staging, StandardCopyOption.REPLACE_EXISTING);
			Files.move(staging, directory.resolve(name), StandardCopyOption.REPLACE_EXISTING);
			return List.of(name);
		}
		finally{
			Files.deleteIfExists(staging);
		}
	}

	/**
	 * Unpacks the file: only plain files of the accepted kinds, nothing outside the folder, no name twice; all of them are written, or none
	 * (if a file cannot be put in place the ones already there are removed and the ones they replaced are restored).
	 *
	 * @return	The names of the files that were written.
	 */
	static List<String> unpack(final Path zip, final Path directory, final Set<String> accepted, final String label) throws IOException{
		Files.createDirectories(directory);
		final Path staging = Files.createTempDirectory(directory, ".staging-");
		try{
			final List<Path> files = new ArrayList<>();
			final Set<String> seen = new HashSet<>();
			long total = 0;
			try(final InputStream in = Files.newInputStream(zip);
					final ZipInputStream zis = new ZipInputStream(in)){
				ZipEntry entry;
				while((entry = zis.getNextEntry()) != null){
					if(entry.isDirectory())
						continue;

					final String name = entry.getName();
					//(the names come from the network: they must not lead outside the folder)
					if(!isAccepted(name, accepted) || files.size() >= MAX_FILES)
						throw new IOException("Unexpected file in " + label + ": " + name);
					//(the same name twice would silently replace the first file, whatever the case sensitivity of the file system)
					if(!seen.add(name.toLowerCase(Locale.ROOT)))
						throw new IOException("Duplicate file in " + label + ": " + name);

					final Path file = staging.resolve(name);
					try(final OutputStream out = Files.newOutputStream(file)){
						total += copyLimited(zis, out, MAX_UNPACKED_BYTES - total, label);
					}
					files.add(file);
				}
			}
			if(files.isEmpty())
				throw new IOException(label + " is empty");

			return place(files, directory, staging.resolve(BACKUP));
		}
		finally{
			deleteTree(staging);
		}
	}

	/** Moves the files into the folder, all or none: on a failure the files already placed are removed and the replaced ones restored. */
	private static List<String> place(final List<Path> files, final Path directory, final Path backup) throws IOException{
		Files.createDirectories(backup);
		final List<Path> placed = new ArrayList<>();
		final Map<Path, Path> replaced = new HashMap<>();
		try{
			for(final Path file : files){
				final Path target = directory.resolve(file.getFileName());
				if(Files.exists(target)){
					final Path saved = backup.resolve(file.getFileName());
					Files.move(target, saved, StandardCopyOption.REPLACE_EXISTING);
					replaced.put(target, saved);
				}
				Files.move(file, target, StandardCopyOption.REPLACE_EXISTING);
				placed.add(target);
			}
		}
		catch(final IOException | RuntimeException e){
			for(final Path target : placed)
				try{
					Files.deleteIfExists(target);
				}
				catch(final IOException ignored){
					//nothing more can be done for this one
				}
			for(final Map.Entry<Path, Path> entry : replaced.entrySet())
				try{
					Files.move(entry.getValue(), entry.getKey(), StandardCopyOption.REPLACE_EXISTING);
				}
				catch(final IOException ignored){
					//the same
				}
			throw e;
		}

		final List<String> names = new ArrayList<>(files.size());
		for(final Path file : files)
			names.add(file.getFileName().toString());
		return names;
	}

	private static boolean isAccepted(final String name, final Set<String> accepted){
		if(!ComponentCatalog.isPlainFileName(name))
			return false;

		final int dot = name.lastIndexOf('.');
		return (dot > 0 && accepted.contains(name.substring(dot + 1).toLowerCase(Locale.ROOT)));
	}

	private static long copyLimited(final InputStream in, final OutputStream out, final long limit, final String label) throws IOException{
		final byte[] buffer = new byte[64 * 1024];
		long copied = 0;
		int read;
		while((read = in.read(buffer)) >= 0){
			copied += read;
			if(copied > limit)
				throw new IOException(label + " is too big once unpacked");

			out.write(buffer, 0, read);
		}
		return copied;
	}


	private static String key(final Component component){
		return component.target() + "." + component.id();
	}

	private static Path registryFile(final Path directory){
		final Path parent = directory.toAbsolutePath().getParent();
		return (parent != null? parent: directory).resolve(REGISTRY);
	}

	private static Properties readRegistry(final Path file){
		final Properties registry = new Properties();
		if(Files.isRegularFile(file))
			try(final InputStream in = Files.newInputStream(file)){
				registry.load(in);
			}
			catch(final IOException | IllegalArgumentException ignored){
				//a registry that cannot be read is as if empty: the components are told as not installed
			}
		return registry;
	}

	private static void remember(final Path directory, final String key, final String sha256, final List<String> names) throws IOException{
		final String value = entryValue(sha256, names);
		update(directory, registry -> registry.setProperty(key, value));
	}

	private static void forget(final Path directory, final String key) throws IOException{
		update(directory, registry -> registry.remove(key));
	}

	private static synchronized void update(final Path directory, final Consumer<Properties> change) throws IOException{
		final Path file = registryFile(directory);
		Files.createDirectories(file.getParent());
		//the lock of the file, beside the monitor of the JVM: another instance of the application must not read the registry between the
		//read and the write of this one, or the entry of one of them is lost
		try(final FileChannel channel = FileChannel.open(file.resolveSibling(REGISTRY + ".lock"), StandardOpenOption.CREATE,
				StandardOpenOption.WRITE);
				final FileLock ignored = channel.lock()){
			final Properties registry = readRegistry(file);
			change.accept(registry);

			final Path staging = Files.createTempFile(file.getParent(), ".registry-", ".part");
			try{
				try(final OutputStream out = Files.newOutputStream(staging)){
					registry.store(out, "The optional components installed by the application (target.id = SHA-256;file;file...)");
				}
				Files.move(staging, file, StandardCopyOption.REPLACE_EXISTING);
			}
			finally{
				Files.deleteIfExists(staging);
			}
		}
	}

	private static void deleteTree(final Path directory){
		try(final Stream<Path> walk = Files.walk(directory)){
			walk.sorted(Comparator.reverseOrder())
				.forEach(path -> {
					try{
						Files.deleteIfExists(path);
					}
					catch(final IOException ignored){
						//a leftover in the temporary folder is not worth an error
					}
				});
		}
		catch(final IOException ignored){
			//the same
		}
	}

}
