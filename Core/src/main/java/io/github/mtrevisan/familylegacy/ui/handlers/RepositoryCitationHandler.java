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
package io.github.mtrevisan.familylegacy.ui.handlers;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.IdentifierReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RepositoryCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.RepositoryReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.ui.api.RecordDialog;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import org.apache.commons.lang3.StringUtils;

import java.awt.Window;
import java.util.ArrayList;
import java.util.List;


/**
 * Handler for {@code REPOSITORY_CITATION} entities according to FLEF 0.2.0.
 */
public class RepositoryCitationHandler extends AbstractRecordTypeHandler<RecordDialog>{

	public static final String TYPE = RepositoryCitationReader.TYPE;
	public static final String CITED_TYPE = RepositoryReader.TYPE;


	private static final class SingletonHelper{
		private static final RepositoryCitationHandler INSTANCE = new RepositoryCitationHandler();
	}


	public static RepositoryCitationHandler getInstance(){
		return SingletonHelper.INSTANCE;
	}


	@Override
	public boolean isTopLevelEntity(){
		return false;
	}

	@Override
	public String getLabel(){
		return I18N.t("confirmation.exist_record.repository_citation");
	}

	@Override
	public String getType(){
		return TYPE;
	}

	@Override
	public String getCitedType(){
		return (!isTopLevelEntity()? CITED_TYPE: null);
	}

	@Override
	public RecordTypeHandler<?> getParentHandler(){
		return RepositoryHandler.getInstance();
	}

	@Override
	public String getDisplayText(final FLEFRecord record, final FLEFModel model){
		if(record == null)
			return GUIHelper.EMPTY_TEXT;

		final String repositoryId = RepositoryCitationReader.extractRepository(record);
		final FLEFRecord repository = model.getRecordById(repositoryId);
		final StringBuilder text = new StringBuilder("“ ")
			.append(repository != null? RepositoryHandler.getInstance().getDisplayText(repository, model): GUIHelper.EMPTY_TEXT);
		//where the source is found in the repository
		final List<String> identifiers = new ArrayList<>(0);
		for(final FLEFRecord identifier : RepositoryCitationReader.extractIdentifiers(record)){
			final String value = StringUtils.trimToNull(IdentifierReader.extractValue(identifier));
			if(value != null)
				identifiers.add(value);
		}
		if(!identifiers.isEmpty())
			text.append(" (")
				.append(String.join(", ", identifiers))
				.append(')');
		return text.toString();
	}

	@Override
	public RecordDialog createNewDialog(final Window parent, final FLEFModel model){
		return RecordDialogs.createNew(TYPE, parent, model);
	}

	@Override
	public RecordDialog createEditDialog(final Window parent, final FLEFModel model, final FLEFRecord record){
		return RecordDialogs.createEdit(TYPE, parent, model, record);
	}


}
