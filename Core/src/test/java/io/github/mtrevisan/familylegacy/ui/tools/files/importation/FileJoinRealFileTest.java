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
package io.github.mtrevisan.familylegacy.ui.tools.files.importation;

import io.github.mtrevisan.familylegacy.importer.FileImporters;
import io.github.mtrevisan.familylegacy.io.FLEFValidator;
import io.github.mtrevisan.familylegacy.io.merger.FileJoin;
import io.github.mtrevisan.familylegacy.io.merger.manual.MergeGrammar;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;


/** Adding to a real file the same file read again: everything is recognised, nothing is duplicated, and the whole joins. */
class FileJoinRealFileTest{

	private static final Path GEDCOM = Path.of("src", "main", "resources", "tests", "TGC55C.ged");
	private static final String TAG = "Imported on test";


	private static FLEFModel read() throws IOException{
		return FileImporters.available().stream()
			.filter(importer -> importer.id().equals("gedcom"))
			.findFirst()
			.orElseThrow()
			.read(GEDCOM, (percent, message) -> {});
	}


	@Test
	void theSameFileReadTwiceIsUnitedWithItselfAndAddsNothingNew() throws IOException{
		final FLEFModel open = read();
		final int people = open.getRecordsByType(IndividualReader.TYPE).size();
		final int schemaErrors = new FLEFValidator(MergeGrammar.instance()).validateSchema(open).size();

		final FileJoin.Preview preview = FileJoin.preview(MergeGrammar.instance(), open, read(), FileJoin.Mode.UNITE_CERTAIN, Clock.systemUTC());

		Assertions.assertEquals(people, preview.incomingPeople());
		Assertions.assertTrue(preview.newPeople().isEmpty(), "new people: " + preview.newPeople().size());
		Assertions.assertTrue(preview.connectivity().separate().isEmpty());
		Assertions.assertTrue(preview.connectivity().joins());

		FileJoin.apply(open, preview, TAG);

		//nothing was duplicated, and the file is as valid as it was
		Assertions.assertEquals(people, open.getRecordsByType(IndividualReader.TYPE).size());
		Assertions.assertTrue(new FLEFValidator(MergeGrammar.instance()).validateSchema(open).size() <= schemaErrors);
	}

	@Test
	void joiningTwiceChangesNothingTheSecondTime() throws IOException{
		final FLEFModel open = read();
		FileJoin.apply(open, FileJoin.preview(MergeGrammar.instance(), open, read(), FileJoin.Mode.UNITE_CERTAIN, Clock.systemUTC()), TAG);
		final int records = open.getRecordCount();

		final FileJoin.Preview again = FileJoin.preview(MergeGrammar.instance(), open, read(), FileJoin.Mode.UNITE_CERTAIN, Clock.systemUTC());
		FileJoin.apply(open, again, TAG);

		Assertions.assertEquals(records, open.getRecordCount());
		Assertions.assertTrue(again.newPeople().isEmpty());
	}

}
