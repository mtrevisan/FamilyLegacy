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
import org.apache.commons.lang3.StringUtils;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;


/**
 * Handler for PRIVACY records.
 * <p>
 * Structure:
 * <pre>
 * // Specifies how this structure may be displayed, exported, or distributed. The privacy expresses the intent of the data contributor and should be
 * // respected regardless of any automatic privacy policy applied by the receiving system.
 * struct PrivacyStructure {
 *   level: enum {
 *     public,        // information may be freely displayed, exported, and distributed
 *     restricted,    // information should be treated with caution and may be omitted from public reports, exports, or distributions
 *     confidential   // information should not normally be displayed, exported, or included in public distributions
 *   }
 *   reason?: enum {   // Standardized reason for the restriction. Custom values MAY be supplied for application-specific needs. REASON SHOULD be omitted when LEVEL is public.
 *     living_person, privacy_law, copyright, repository_license, sensitive_information
 *   } | Text
 *   expires?: DateTime    // the date this restriction expires
 * }
 * </pre>
 */
public final class PrivacyReader{

	public static final String TAG_PRIVACY = "privacy";
	public static final String TAG_LEVEL = "level";
	public static final String TAG_REASON = "reason";
	public static final String TAG_EXPIRES = "expires";

	public static final String ENUM_LEVEL_PUBLIC = "public";
	public static final String ENUM_LEVEL_RESTRICTED = "restricted";
	public static final String ENUM_LEVEL_CONFIDENTIAL = "confidential";
	public static final String[] LEVELS = {
		ENUM_LEVEL_PUBLIC,
		ENUM_LEVEL_RESTRICTED,
		ENUM_LEVEL_CONFIDENTIAL
	};

	public static final String ENUM_REASON_LIVING_PERSON = "living_person";
	public static final String ENUM_REASON_PRIVACY_LAW = "privacy_law";
	public static final String ENUM_REASON_COPYRIGHT = "copyright";
	public static final String ENUM_REASON_REPOSITORY_LICENSE = "repository_license";
	public static final String ENUM_REASON_SENSITIVE_INFORMATION = "sensitive_information";
	public static final String[] REASONS = {
		ENUM_REASON_LIVING_PERSON,
		ENUM_REASON_PRIVACY_LAW,
		ENUM_REASON_COPYRIGHT,
		ENUM_REASON_REPOSITORY_LICENSE,
		ENUM_REASON_SENSITIVE_INFORMATION
	};


	private PrivacyReader(){}


	public static String extractLevel(final FLEFRecord record){
		//(case and surrounding blanks do not matter: "Confidential" is confidential, and a level read as public by mistake would let a private
		//record out in an export)
		final String level = StringUtils.strip(FLEFRecordHelper.getChildValue(record, TAG_LEVEL));
		if(ENUM_LEVEL_RESTRICTED.equalsIgnoreCase(level))
			return ENUM_LEVEL_RESTRICTED;
		if(ENUM_LEVEL_CONFIDENTIAL.equalsIgnoreCase(level))
			return ENUM_LEVEL_CONFIDENTIAL;
		return ENUM_LEVEL_PUBLIC;
	}

	public static boolean isPublic(final String level){
		return ENUM_LEVEL_PUBLIC.equalsIgnoreCase(level);
	}

	public static boolean isRestricted(final String level){
		return ENUM_LEVEL_RESTRICTED.equalsIgnoreCase(level);
	}

	public static boolean isConfidential(final String level){
		return ENUM_LEVEL_CONFIDENTIAL.equalsIgnoreCase(level);
	}

	public static String extractReason(final FLEFRecord record){
		return FLEFRecordHelper.getChildValue(record, TAG_REASON);
	}

	public static String extractExpires(final FLEFRecord record){
		return FLEFRecordHelper.getChildValue(record, TAG_EXPIRES);
	}

}
