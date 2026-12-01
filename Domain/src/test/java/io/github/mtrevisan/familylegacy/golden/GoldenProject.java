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
package io.github.mtrevisan.familylegacy.golden;

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.search.query.QueryJson;
import io.github.mtrevisan.familylegacy.search.query.QueryNode;
import io.github.mtrevisan.familylegacy.util.MiniJson;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;


/**
 * The fixed project that the tests of the questions ask (see {@code golden/golden.flef}): the Rossi family of Treviso, nine individuals made
 * up for the tests, and the questions about it with the answers that are known ({@code golden/questions.json}). A feature that answers
 * questions about a file is tested against these, so that the answer is the one somebody wrote by hand and not the one the code gives.
 */
public final class GoldenProject{

	/**
	 * A question with its known answer.
	 *
	 * @param id	A short name.
	 * @param question	The question, as the user would ask it.
	 * @param query	The question as a search definition.
	 * @param answer	The identifiers of the individuals that answer it, in the order of the file.
	 */
	public record Question(String id, String question, QueryNode query, List<String> answer){}


	private static final String FILE = "/golden/golden.flef";
	private static final String QUESTIONS = "/golden/questions.json";


	private GoldenProject(){}


	/** @return	A new model of the project, with its tags (they are not in the file). */
	public static FLEFModel model(){
		final FLEFModel model = new FLEFParser().parse(read(FILE));
		final Map<?, ?> tags = (Map<?, ?>)questionsFile().get("tags");
		if(tags != null)
			for(final Map.Entry<?, ?> entry : tags.entrySet())
				for(final Object tag : (List<?>)entry.getValue())
					model.tags()
						.add((String)entry.getKey(), (String)tag);
		return model;
	}

	/** @return	The questions with their answers. */
	public static List<Question> questions(){
		final List<Question> questions = new ArrayList<>();
		for(final Object item : (List<?>)questionsFile().get("questions")){
			final Map<?, ?> map = (Map<?, ?>)item;
			final List<String> answer = new ArrayList<>();
			for(final Object id : (List<?>)map.get("answer"))
				answer.add((String)id);
			questions.add(new Question((String)map.get("id"), (String)map.get("question"), QueryJson.fromValue(map.get("query")), answer));
		}
		return questions;
	}


	private static Map<?, ?> questionsFile(){
		return (Map<?, ?>)MiniJson.parse(read(QUESTIONS));
	}

	private static String read(final String resource){
		try(final InputStream stream = GoldenProject.class.getResourceAsStream(resource)){
			if(stream == null)
				throw new IllegalStateException("Missing test resource " + resource);

			return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
		}
		catch(final IOException e){
			throw new IllegalStateException(e);
		}
	}

}
