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
package io.github.mtrevisan.reports;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;


/**
 * The images that a renderer puts inside its output (a book, a website): which file is usable (extension in a whitelist, a safe SVG,
 * readable), the name it has in the output ({@code <folder>/image-N.<extension>}, N being the order of registration) and, if wanted, the
 * recognition of the same bytes under two different files (by a digest computed in streaming: no image is held in memory).
 * <p>
 * An unusable file is remembered, so that it is tried once. Not thread safe.
 * </p>
 */
public final class ReportImages{

	private static final System.Logger LOGGER = System.getLogger(ReportImages.class.getName());


	/**
	 * An image of the output.
	 *
	 * @param href	The address in the output.
	 * @param extension	The extension of the file, in lower case (without the dot).
	 * @param file	The file (absolute, normalized).
	 * @param digest	The SHA-256 of the content, in hexadecimal ({@code null} if the content is not used to recognize the images).
	 */
	public record Image(String href, String extension, Path file, String digest){}

	/** Puts a new image in the output. */
	@FunctionalInterface
	public interface Copier{
		void copy(Image image) throws IOException;
	}


	private final String folder;
	private final Set<String> extensions;
	private final boolean dedupeByContent;
	private final Map<Path, Image> byPath = new HashMap<>();
	private final Map<String, Image> distinct = new LinkedHashMap<>();
	private final Set<Path> unusable = new HashSet<>();


	/**
	 * @param folder	The folder of the images in the output (without the trailing slash).
	 * @param extensions	The accepted extensions (lower case, without the dot).
	 * @param dedupeByContent	Whether two files with the same bytes are the same image.
	 */
	public ReportImages(final String folder, final Set<String> extensions, final boolean dedupeByContent){
		this.folder = folder;
		this.extensions = extensions;
		this.dedupeByContent = dedupeByContent;
	}


	/** @return	The images, in the order of registration. */
	public Collection<Image> all(){
		return distinct.values();
	}

	/** @return	The digests of the contents of the images, in the order of registration (empty if the content is not used). */
	public List<String> digests(){
		final List<String> digests = new ArrayList<>(distinct.size());
		for(final Image image : distinct.values())
			if(image.digest() != null)
				digests.add(image.digest());
		return digests;
	}

	/** @return	The absolute normalized path ({@code null} for {@code null}). */
	public static Path resolve(final Path file){
		return (file != null? file.toAbsolutePath().normalize(): null);
	}

	/** @return	The extension in lower case, without the dot ({@code null} if there is none). */
	public static String extension(final Path file){
		final Path fileName = file.getFileName();
		if(fileName == null)
			return null;

		final String name = fileName.toString();
		final int dot = name.lastIndexOf('.');
		return (dot >= 0? name.substring(dot + 1).toLowerCase(Locale.ROOT): null);
	}

	/**
	 * @param file	The file (can be {@code null}).
	 * @return	The digest SHA-256, in hexadecimal, of the content of the file (read in streaming).
	 * @throws IOException	If the file cannot be read.
	 */
	public static String sha256(final Path file) throws IOException{
		final MessageDigest digest;
		try{
			digest = MessageDigest.getInstance("SHA-256");
		}
		catch(final NoSuchAlgorithmException nsae){
			//every Java platform has SHA-256
			throw new IllegalStateException(nsae);
		}
		try(final InputStream in = Files.newInputStream(file);
				final DigestInputStream digesting = new DigestInputStream(in, digest)){
			digesting.transferTo(OutputStream.nullOutputStream());
		}
		return HexFormat.of()
			.formatHex(digest.digest());
	}

	/**
	 * Registers a file, copying it into the output through {@code copier} if it is a new image.
	 *
	 * @param file	The file (can be {@code null}).
	 * @param copier	Puts a new image in the output (can be {@code null}: nothing to copy); if it fails the image is not registered (and
	 * 	it is tried again the next time).
	 * @return	The image as it is in the output, {@code null} if the file cannot be used (missing, unreadable, of an unknown format, an unsafe
	 * 	SVG).
	 */
	public Image register(final Path file, final Copier copier){
		if(file == null)
			return null;

		final Path key = resolve(file);
		final Image known = byPath.get(key);
		if(known != null)
			return known;
		if(unusable.contains(key))
			return null;

		final String extension = extension(key);
		if(extension == null || !extensions.contains(extension)){
			unusable.add(key);
			return null;
		}

		//an SVG can carry scripts, handlers of events or references to the network
		if("svg".equals(extension) && !ReportSvg.isSafe(key)){
			LOGGER.log(System.Logger.Level.WARNING, "Unsafe or unreadable SVG image not used: {0}", key);
			unusable.add(key);
			return null;
		}

		final String digest;
		try{
			digest = (dedupeByContent? sha256(key): null);
		}
		catch(final IOException ioe){
			LOGGER.log(System.Logger.Level.WARNING, "Image not used: {0} ({1})", key, ioe.toString());
			unusable.add(key);
			return null;
		}
		final String contentKey = (dedupeByContent? digest: key.toString());
		Image image = distinct.get(contentKey);
		if(image == null){
			image = new Image(folder + "/image-" + (distinct.size() + 1) + "." + extension, extension, key, digest);
			if(copier != null)
				try{
					copier.copy(image);
				}
				catch(final IOException ioe){
					LOGGER.log(System.Logger.Level.WARNING, "Image not copied: {0} ({1})", key, ioe.toString());
					return null;
				}
			distinct.put(contentKey, image);
		}
		byPath.put(key, image);
		return image;
	}

}
