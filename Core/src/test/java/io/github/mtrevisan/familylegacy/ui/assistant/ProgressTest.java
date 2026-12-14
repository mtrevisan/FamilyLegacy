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
package io.github.mtrevisan.familylegacy.ui.assistant;

import io.github.mtrevisan.familylegacy.assistant.AssistantAction;
import io.github.mtrevisan.familylegacy.assistant.AssistantContext;
import io.github.mtrevisan.familylegacy.assistant.AssistantContributor;
import io.github.mtrevisan.familylegacy.assistant.Diagnostic;
import io.github.mtrevisan.familylegacy.assistant.DiagnosticProvider;
import io.github.mtrevisan.familylegacy.assistant.chronology.ChronologyAssistantContributor;
import io.github.mtrevisan.familylegacy.assistant.consanguinity.ConsanguinityAssistantContributor;
import io.github.mtrevisan.familylegacy.importer.gedcom.GEDCOMParser;
import io.github.mtrevisan.familylegacy.importer.gedcom.converters.GEDCOMToFLEFConverter;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.quality.DuplicateFinderService;
import io.github.mtrevisan.familylegacy.ui.assistant.relationship.RelationshipAssistantContributor;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleConsumer;


/** The calculations that take time tell how far they are, so that the user knows when the data will be there. */
class ProgressTest{

	/** @return	A model of many individuals who share a few names, so that there are many pairs to compare. */
	private static FLEFModel model(final int individuals) throws IOException{
		final StringBuilder gedcom = new StringBuilder("0 HEAD\n1 CHAR UTF-8\n");
		final String[] names = {"Mario /Rossi/", "Anna /Rossi/", "Pietro /Bianchi/", "Maria /Bianchi/"};
		for(int i = 0; i < individuals; i ++)
			gedcom.append("0 @I").append(i + 1).append("@ INDI\n1 NAME ").append(names[i % names.length])
				.append("\n1 SEX M\n1 BIRT\n2 DATE 1 JAN ").append(1800 + i % 10).append("\n");
		return new GEDCOMToFLEFConverter().convert(new GEDCOMParser().parse(new StringReader(gedcom.toString())));
	}

	private static void assertMonotone(final List<Double> values){
		Assertions.assertFalse(values.isEmpty());
		double previous = 0.;
		for(final double value : values){
			Assertions.assertTrue(value >= 0. && value <= 1., String.valueOf(value));
			Assertions.assertTrue(value >= previous - 1e-12, value + " after " + previous);
			previous = value;
		}
	}


	@Test
	void theSearchForDuplicatesTellsHowFarItIsAndEndsWithAll() throws IOException{
		final List<Double> values = new ArrayList<>();

		DuplicateFinderService.find(model(400), new DuplicateFinderService.Options(), values::add);

		assertMonotone(values);
		Assertions.assertEquals(1., values.getLast(), 1e-12);
		//it reports many times, not only at the end
		Assertions.assertTrue(values.size() > 10, String.valueOf(values.size()));
		//and the first reports are of the description of the individuals, before the comparison of the pairs
		Assertions.assertTrue(values.getFirst() < 0.3, String.valueOf(values.getFirst()));
	}

	@Test
	void theResultOfTheSearchIsTheSameWithOrWithoutTheProgress() throws IOException{
		final FLEFModel model = model(120);

		final List<DuplicateFinderService.Candidate> without = DuplicateFinderService.find(model, new DuplicateFinderService.Options());
		final List<DuplicateFinderService.Candidate> with = DuplicateFinderService.find(model, new DuplicateFinderService.Options(),
			fraction -> {});

		Assertions.assertEquals(without.size(), with.size());
		for(int i = 0; i < with.size(); i ++){
			Assertions.assertEquals(without.get(i).left().id(), with.get(i).left().id());
			Assertions.assertEquals(without.get(i).score(), with.get(i).score());
		}
	}

	@Test
	void aSearchThatIsInterruptedStopsAndIsCancelled() throws Exception{
		final FLEFModel model = model(400);
		final Throwable[] thrown = new Throwable[1];
		final Thread thread = new Thread(() -> {
			try{
				DuplicateFinderService.find(model, new DuplicateFinderService.Options(), fraction -> Thread.currentThread().interrupt());
			}
			catch(final Throwable t){
				thrown[0] = t;
			}
		});

		thread.start();
		thread.join(30_000);

		Assertions.assertFalse(thread.isAlive());
		Assertions.assertInstanceOf(java.util.concurrent.CancellationException.class, thrown[0]);
	}

	@Test
	void theAssistantTellsHowFarItIsAndEachProviderIsAnEqualShare(){
		final ResearchAssistantService service = new ResearchAssistantService();
		service.register(new AssistantContributor(){
			@Override
			public List<AssistantAction> actions(){
				return List.of();
			}

			@Override
			public List<DiagnosticProvider> diagnosticProviders(){
				return List.of(
					//a provider that does not tell: it is done when it returns
					context -> List.of(),
					//a provider that does
					new DiagnosticProvider(){
						@Override
						public List<Diagnostic> diagnose(final AssistantContext context){
							return List.of();
						}

						@Override
						public List<Diagnostic> diagnose(final AssistantContext context, final DoubleConsumer progress){
							progress.accept(0.5);
							progress.accept(2.);
							return List.of();
						}
					});
			}
		});
		final List<Double> values = new ArrayList<>();

		service.diagnose(new SwingAssistantContext(null, null, new FLEFModel()), values::add);

		assertMonotone(values);
		//two providers: the first one is half of the work, the second one tells half of its half, then all of it (a value out of range is cut)
		Assertions.assertEquals(List.of(0., 0.5, 0.75, 1., 1.), values);
	}

	@Test
	void theSlowAssistantsTellHowFarTheyAreAndEndWithAll() throws IOException{
		final FLEFModel model = model(60);
		for(final AssistantContributor contributor : List.of(new ChronologyAssistantContributor(), new RelationshipAssistantContributor(),
				new ConsanguinityAssistantContributor())){
			final List<Double> values = new ArrayList<>();
			final ResearchAssistantService service = new ResearchAssistantService();
			service.register(contributor);

			service.diagnose(new SwingAssistantContext(null, null, model), values::add);

			assertMonotone(values);
			Assertions.assertEquals(1., values.getLast(), 1e-12, contributor.getClass().getSimpleName());
			//the provider itself tells more than the start and the end of the share it has
			Assertions.assertTrue(values.size() >= 3, contributor.getClass().getSimpleName() + ": " + values);
		}
	}

	@Test
	void theIndicatorTellsHowFarTheComputationIs(){
		final ResearchAssistantService service = new ResearchAssistantService();
		final double[] during = {-1.};
		final AssistantIndicator[] indicator = new AssistantIndicator[1];
		service.register(new AssistantContributor(){
			@Override
			public List<AssistantAction> actions(){
				return List.of();
			}

			@Override
			public List<DiagnosticProvider> diagnosticProviders(){
				return List.of(new DiagnosticProvider(){
					@Override
					public List<Diagnostic> diagnose(final AssistantContext context){
						return List.of();
					}

					@Override
					public List<Diagnostic> diagnose(final AssistantContext context, final DoubleConsumer progress){
						progress.accept(0.5);
						during[0] = indicator[0].progress();
						return List.of();
					}
				});
			}
		});
		indicator[0] = new AssistantIndicator(service, () -> new SwingAssistantContext(null, null, new FLEFModel()), () -> false,
			Runnable::run, Runnable::run, System::currentTimeMillis);

		Assertions.assertEquals(0., indicator[0].progress());

		indicator[0].onTimer();

		Assertions.assertEquals(0.5, during[0], 1e-9);
		//when the computation is over there is no bar
		Assertions.assertEquals(0., indicator[0].progress());
	}

	@Test
	void theAssistantWithoutAListenerStillWorks(){
		final ResearchAssistantService service = new ResearchAssistantService();

		Assertions.assertTrue(service.diagnose(new SwingAssistantContext(null, null, new FLEFModel())).isEmpty());
	}

}
