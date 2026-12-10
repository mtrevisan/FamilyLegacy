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
package io.github.mtrevisan.familylegacy.io.model.readers;

import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.util.SoftwareInfo;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;


/**
 * Handler for HEADER records.
 * <p>
 * Structure:
 * <pre>
 * struct Header {
 *   protocol: struct {
 *     name: Text        // the name of the protocol
 *     version: SemVer   // the version of the protocol. It is defined and changed by the creators of the product.
 *   }
 *   source?: struct {
 *     name?: Text        // the human-readable name of the software product that produced this file
 *     version?: SemVer   // the version of the software product. It is defined and changed by the creators of the product.
 *     organization?: Text   // the name of the organization or person that produced or commissioned the product
 *   }
 *   date: Date         // the date this source was created
 *   copyright?: Text   // a copyright statement needed to protect the copyrights of the submitter of this file
 *   submitter?: struct {
 *     contact*: ContactStructure   // contact information for the submitter (phone, email, web, etc.)
 *     remark?: Text                // any notes related to the submitter
 *   }
 *   scope?: Text       // a brief description of the file's genealogical scope (e.g., "Ancestors of John Doe")
 * }
* </pre>
 */
public final class HeaderReader{

	public static final String TYPE = "HEADER";

	/** The name of the protocol, as the header of every file declares it. */
	public static final String PROTOCOL_NAME = "Family LEgacy Format";
	/** The version of the protocol this software reads and writes. */
	public static final String PROTOCOL_VERSION = "0.2.0";

	/** The tag of the block of the header (the grammar names it the same: the model cannot depend on the grammar). */
	public static final String TAG_HEADER = "header";
	public static final String TAG_PROTOCOL = "protocol";
	public static final String TAG_NAME = "name";
	public static final String TAG_PROTOCOL_NAME = FLEFRecordHelper.composePath(TAG_PROTOCOL, TAG_NAME);
	public static final String TAG_VERSION = "version";
	public static final String TAG_PROTOCOL_VERSION = FLEFRecordHelper.composePath(TAG_PROTOCOL, TAG_VERSION);
	public static final String TAG_SOURCE = "source";
	public static final String TAG_SOURCE_NAME = FLEFRecordHelper.composePath(TAG_SOURCE, TAG_NAME);
	public static final String TAG_SOURCE_VERSION = FLEFRecordHelper.composePath(TAG_SOURCE, TAG_VERSION);
	public static final String TAG_SOURCE_ORGANIZATION = "organization";
	public static final String TAG_DATE = "date";
	public static final String TAG_COPYRIGHT = "copyright";
	public static final String TAG_SUBMITTER = "submitter";
	public static final String TAG_SUBMITTER_CONTACT = FLEFRecordHelper.composePath(TAG_SUBMITTER, "contact");
	public static final String TAG_SUBMITTER_REMARK = FLEFRecordHelper.composePath(TAG_SUBMITTER, "remark");
	public static final String TAG_SCOPE = "scope";


	private HeaderReader(){}


	/**
	 * @return	The header of a file written now by this software: the protocol (name and version), the software and the date, which are
	 * 	what the protocol requires of every file.
	 */
	public static FLEFRecord create(){
		return FLEFRecord.createChildWithTag(TAG_HEADER)
			.addChild(FLEFRecord.createChildWithTag(TAG_PROTOCOL)
				.addChild(FLEFRecord.createChildWithTagAndValue(TAG_NAME, PROTOCOL_NAME))
				.addChild(FLEFRecord.createChildWithTagAndValue(TAG_VERSION, PROTOCOL_VERSION)))
			.addChild(FLEFRecord.createChildWithTag(TAG_SOURCE)
				.addChild(FLEFRecord.createChildWithTagAndValue(TAG_NAME, SoftwareInfo.NAME))
				.addChild(FLEFRecord.createChildWithTagAndValue(TAG_VERSION, SoftwareInfo.version()))
				.addChild(FLEFRecord.createChildWithTagAndValue(TAG_SOURCE_ORGANIZATION, SoftwareInfo.ORGANIZATION)))
			.addChild(FLEFRecord.createChildWithTagAndValue(TAG_DATE,
				DateTimeFormatter.ISO_INSTANT.format(Instant.now().truncatedTo(ChronoUnit.SECONDS))));
	}

}
