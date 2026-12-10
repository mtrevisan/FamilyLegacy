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
import io.github.mtrevisan.familylegacy.io.model.readers.ConclusionReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.ui.api.RecordDialog;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import org.apache.commons.lang3.Strings;

import java.awt.Window;
import java.util.List;


public class ConclusionTargetHandler extends AbstractRecordTypeHandler<RecordDialog>{

	public static final String TYPE = "CONCLUSION_TARGET";


	private static final class SingletonHelper{
		private static final ConclusionTargetHandler INSTANCE = new ConclusionTargetHandler();
	}


	public static ConclusionTargetHandler getInstance(){
		return SingletonHelper.INSTANCE;
	}


	@Override
	public boolean isTopLevelEntity(){
		return false;
	}

	@Override
	public String getLabel(){
		return I18N.t("confirmation.exist_record.conclusion.target");
	}

	@Override
	public String getType(){
		return TYPE;
	}

	@Override
	public RecordTypeHandler<?> getRecordHandler(){
		return ConclusionHandler.getInstance();
	}

	@Override
	public List<FLEFRecord> findReferences(final FLEFModel model, final String recordId,
			final String parentEntityType){
		return model.getRecordsByType(ConclusionHandler.TYPE).stream()
			.filter(conclusion -> {
				final List<FLEFRecord> resolves = FLEFRecordHelper.findChildren(conclusion, ConclusionReader.TAG_RESOLVES);
				for(final FLEFRecord resolve : resolves){
					final FLEFRecord resolveCitation = resolve.getTheOnlyChild();
					if(resolveCitation != null && !resolveCitation.isEmpty()){
						final String resolveTag = resolveCitation.getTag();
						final String resolveXRef = resolveCitation.getValue();
						if(Strings.CI.equals(resolveTag, parentEntityType) && recordId != null && recordId.equals(resolveXRef))
							return true;
					}
				}
				return false;
			})
			.toList();
	}

	@Override
	public String getDisplayText(final FLEFRecord record, final FLEFModel model){
		if(record == null)
			return GUIHelper.EMPTY_TEXT;

		final RecordTypeHandler<?> handler = HandlerRegistry.getHandler(record.getTag());
		return handler.getDisplayText(record, model);
	}

	@Override
	public RecordDialog createNewDialog(final Window parent, final FLEFModel model){
		final RecordTypeHandler<?> handler = getRecordHandler();
		return handler.createNewDialog(parent, model);
	}

	@Override
	public RecordDialog createEditDialog(final Window parent, final FLEFModel model, final FLEFRecord record){
		final RecordTypeHandler<?> handler = HandlerRegistry.getHandler(record.getTag());
		return handler.createEditDialog(parent, model, record);
	}

}
