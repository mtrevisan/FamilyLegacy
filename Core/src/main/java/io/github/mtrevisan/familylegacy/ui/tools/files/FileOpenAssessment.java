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

package io.github.mtrevisan.familylegacy.ui.tools.files;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.grammar.DateTimeNormalizer;
import io.github.mtrevisan.familylegacy.io.grammar.EnumCaseNormalizer;
import io.github.mtrevisan.familylegacy.io.merger.manual.MergeGrammar;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.HeaderReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import org.apache.commons.lang3.StringUtils;

import javax.swing.JOptionPane;
import java.awt.Component;
import java.util.ArrayList;
import java.util.List;


/**
 * What to tell the user, and what to repair, when a file has been read: the problems the parser found, the ids found twice (the earlier
 * record is lost when the file is written back, so the user decides), the file without a header, and the file written by a newer
 * version of the format.
 * <p>
 * The protocol version of the header is raised to the one this software writes when it is lower (a file read and written by this
 * software follows this version, and the migrations of the old layouts have already changed it).
 */
public final class FileOpenAssessment{

	/** The most problems that the message lists. */
	static final int MAX_LISTED = 10;


	private final List<String> problems;
	private final boolean askToContinue;
	private final boolean headerMissing;
	private final String declaredVersion;


	/**
	 * @param parser	The parser that has just read the model.
	 * @param model	The model read.
	 * @return	The assessment.
	 */
	/**
	 * What every way of loading a file into the application does before the model is taken: normalises the enum tokens and the
	 * date-times, tells the user the problems found (asking whether to go on if an id is found twice), repairs the header.
	 * To be called on the event dispatch thread.
	 *
	 * @return	Whether the model is to be used ({@code false}: the user gave up).
	 */
	public static boolean prepare(final FLEFParser parser, final FLEFModel model, final Component owner){
		//the enum tokens read in another case are written in lowercase, as the protocol wants, and the date-times that lack the
		//time or the offset are completed (the user is told about the latter, with the other things found in the file)
		EnumCaseNormalizer.normalize(model, MergeGrammar.instance());
		final int completedDateTimes = DateTimeNormalizer.normalize(model, MergeGrammar.instance());

		final FileOpenAssessment assessment = of(parser, model, completedDateTimes);
		if(!assessment.confirm(owner))
			return false;

		assessment.repairHeader(model);
		return true;
	}

	/**
	 * Tells the user the problems found in the file (all in one dialog). If an id is found twice, the user chooses whether to open the
	 * file anyway or not (the default is not).
	 *
	 * @return	Whether the file is to be opened.
	 */
	private boolean confirm(final Component owner){
		if(!hasProblems())
			return true;

		final String title = I18N.t("open.warnings.title");
		if(!mustAskToContinue()){
			MessageDialogs.show(owner, message(), title, JOptionPane.WARNING_MESSAGE);

			return true;
		}

		final String openAnyway = I18N.t("open.warnings.open_anyway");
		final String cancel = I18N.t("open.warnings.cancel");
		return (JOptionPane.showOptionDialog(owner, message(), title, JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,
			null, new Object[]{openAnyway, cancel}, cancel) == 0);
	}

	public static FileOpenAssessment of(final FLEFParser parser, final FLEFModel model){
		return of(parser, model, 0);
	}

	/**
	 * @param parser	The parser that has just read the model.
	 * @param model	The model read.
	 * @param completedDateTimes	How many date-time values were completed by the automatic fix (an information line tells it).
	 * @return	The assessment.
	 */
	public static FileOpenAssessment of(final FLEFParser parser, final FLEFModel model, final int completedDateTimes){
		final List<String> problems = new ArrayList<>(parser.getWarnings());
		if(completedDateTimes > 0)
			problems.add(I18N.tf("open.warnings.datetime_completed", completedDateTimes));
		final boolean ask = (!parser.getDuplicateIds().isEmpty() || !parser.getCaseClashIds().isEmpty());

		final String version = (parser.isHeaderMissing()
			? null
			: FLEFRecordHelper.getChildValue(model.getHeader(), HeaderReader.TAG_PROTOCOL_VERSION));
		if(version != null && isNewerThanCurrent(version))
			problems.add(I18N.tf("open.warnings.newer_version", version, HeaderReader.PROTOCOL_VERSION));

		return new FileOpenAssessment(problems, ask, parser.isHeaderMissing(), version);
	}

	private FileOpenAssessment(final List<String> problems, final boolean askToContinue, final boolean headerMissing,
			final String declaredVersion){
		this.problems = problems;
		this.askToContinue = askToContinue;
		this.headerMissing = headerMissing;
		this.declaredVersion = declaredVersion;
	}


	/** @return	Whether there is anything to tell the user. */
	public boolean hasProblems(){
		return !problems.isEmpty();
	}

	/** @return	Whether the user has to choose between opening the file anyway and cancelling (an id found twice). */
	public boolean mustAskToContinue(){
		return askToContinue;
	}

	/** @return	The text of the dialog (the first problems only). */
	public String message(){
		final StringBuilder sb = new StringBuilder(I18N.t("open.warnings.intro"));
		final int listed = Math.min(problems.size(), MAX_LISTED);
		for(int i = 0; i < listed; i ++)
			sb.append("\n- ")
				.append(problems.get(i));
		if(problems.size() > listed)
			sb.append("\n")
				.append(I18N.tf("open.warnings.more", problems.size() - listed));
		if(askToContinue)
			sb.append("\n\n")
				.append(I18N.t("open.warnings.duplicates"));
		return sb.toString();
	}

	/**
	 * Repairs the header of the model that is going to be used: a file without a header gets the one of a new file, and a lower
	 * protocol version is raised to the current one (a higher one is left as it is).
	 *
	 * @param model	The model read.
	 */
	public void repairHeader(final FLEFModel model){
		if(headerMissing){
			model.setHeader(HeaderReader.create());

			return;
		}

		if(StringUtils.isBlank(declaredVersion) || isOlderThanCurrent(declaredVersion)){
			final FLEFRecord header = model.getHeader();
			FLEFRecordHelper.updateChildValue(header, HeaderReader.TAG_PROTOCOL_VERSION, HeaderReader.PROTOCOL_VERSION);
			if(StringUtils.isBlank(FLEFRecordHelper.getChildValue(header, HeaderReader.TAG_PROTOCOL_NAME)))
				FLEFRecordHelper.updateChildValue(header, HeaderReader.TAG_PROTOCOL_NAME, HeaderReader.PROTOCOL_NAME);
		}
	}


	/** @return	Whether the version has a higher MAJOR or MINOR than the current one (a higher PATCH is of no concern). */
	static boolean isNewerThanCurrent(final String version){
		final int[] given = parseVersion(version);
		final int[] current = parseVersion(HeaderReader.PROTOCOL_VERSION);
		if(given == null || current == null)
			return false;
		return (given[0] != current[0]? given[0] > current[0]: given[1] > current[1]);
	}

	/** @return	Whether the version is lower than the current one (all of MAJOR, MINOR and PATCH count). */
	static boolean isOlderThanCurrent(final String version){
		final int[] given = parseVersion(version);
		final int[] current = parseVersion(HeaderReader.PROTOCOL_VERSION);
		if(given == null || current == null)
			return false;
		for(int i = 0; i < 3; i ++)
			if(given[i] != current[i])
				return given[i] < current[i];
		return false;
	}

	/** @return	The MAJOR, MINOR and PATCH numbers, {@code null} if the text is not a version of the form {@code n.n.n}. */
	private static int[] parseVersion(final String version){
		final String[] parts = StringUtils.split(StringUtils.trim(version), '.');
		if(parts == null || parts.length < 3)
			return null;

		final int[] result = new int[3];
		for(int i = 0; i < 3; i ++){
			final String part = (i == 2? StringUtils.substringBefore(StringUtils.substringBefore(parts[i], '-'), '+'): parts[i]);
			if(!StringUtils.isNumeric(part))
				return null;

			try{
				result[i] = Integer.parseInt(part);
			}
			catch(final NumberFormatException ignored){
				return null;
			}
		}
		return result;
	}

}
