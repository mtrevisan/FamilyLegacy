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
package io.github.mtrevisan.familylegacy.ui.proposals;

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.NoteReader;
import io.github.mtrevisan.familylegacy.io.model.readers.ResearchTaskReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.proposals.Proposal;
import io.github.mtrevisan.familylegacy.proposals.ProposalDraft;
import io.github.mtrevisan.familylegacy.proposals.ProposalException;
import io.github.mtrevisan.familylegacy.proposals.ProposalInbox;
import io.github.mtrevisan.familylegacy.proposals.ProposalKind;
import io.github.mtrevisan.familylegacy.research.OpenTasks;
import io.github.mtrevisan.familylegacy.ui.dialogs.records.ResearchTaskRecordDialog;
import io.github.mtrevisan.familylegacy.ui.dialogs.structures.NoteStructureDialog;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.Action;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.event.ActionEvent;
import java.util.List;


/** The inbox of the proposals in the application: how it is fed, what accepting does, and the window of the list. */
class ProposalsTest{

	private static final String FLEF = """
		individual I1 {
			name.part {
				type given
				value Anna
			}
		}
		""";


	private static FLEFModel model(){
		return new FLEFParser().parse(FLEF);
	}

	private static ProposalDraft task(final String title){
		return new ProposalDraft(ProposalKind.TASK, title, "Search the register", "The birth has no source", List.of("I1"), "Claude", null, null, null);
	}

	private static JButton button(final Container container, final String text){
		for(final Component component : container.getComponents()){
			if(component instanceof JButton button && text.equals(button.getText()))
				return button;
			if(component instanceof Container child){
				final JButton found = button(child, text);
				if(found != null)
					return found;
			}
		}
		return null;
	}


	@Test
	void aProposalIsCheckedAgainstTheFileAsItIsNow(){
		final FLEFModel[] current = {model()};
		final ProposalsController controller = new ProposalsController(new ProposalInbox());
		controller.install(() -> current[0]);

		final Proposal proposal = controller.submit(task("Find the birth"));

		Assertions.assertEquals(List.of(proposal), controller.pending());
		Assertions.assertEquals(1, controller.pendingCount());
		Assertions.assertEquals("unknown_record", Assertions.assertThrows(ProposalException.class, () -> controller.submit(new ProposalDraft(
			ProposalKind.TASK, "t", "t", "r", List.of("I99"), null, null, null, null))).code());
		current[0] = null;
		Assertions.assertEquals("no_project", Assertions.assertThrows(ProposalException.class, () -> controller.submit(task("Another"))).code());
	}

	@Test
	void aNoteThatWasWrittenInItsEditorIsAddedToItsOwnerAsANote(){
		final FLEFModel model = model();
		final FLEFRecord owner = model.getRecordById("I1");
		final FLEFRecord content = FLEFRecord.createEmpty();
		content.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_TITLE, "Weaver"));
		content.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_KIND, "research"));
		content.addChild(FLEFRecord.createChildWithTagAndValue(NoteReader.TAG_TEXT, "Worked as a weaver in Treviso"));

		ProposalAcceptor.attachNote(owner, content);

		final List<FLEFRecord> notes = FLEFRecordHelper.findChildren(owner, "note");
		Assertions.assertEquals(1, notes.size());
		Assertions.assertEquals("Worked as a weaver in Treviso", NoteReader.extractText(notes.getFirst()));
		Assertions.assertEquals("research", FLEFRecordHelper.getChildValue(notes.getFirst(), NoteReader.TAG_KIND));
	}

	@Test
	void theEditorOfANoteStartsWithTheProposalAndSavesItAsANote() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final FLEFModel model = model();
		final NoteStructureDialog[] dialog = new NoteStructureDialog[1];

		SwingUtilities.invokeAndWait(() -> {
			dialog[0] = NoteStructureDialog.createNew(null, model);
			dialog[0].presetNoteKind("research");
			dialog[0].withDraft("Weaver", "Worked as a weaver in Treviso");
			//the user confirms what the editor shows
			dialog[0].getRootPane().getDefaultButton().doClick();
		});

		Assertions.assertTrue(dialog[0].isSaved());
		final FLEFRecord content = dialog[0].getRecord();
		Assertions.assertEquals("Worked as a weaver in Treviso", NoteReader.extractText(content));
		Assertions.assertEquals("research", FLEFRecordHelper.getChildValue(content, NoteReader.TAG_KIND));
		ProposalAcceptor.attachNote(model.getRecordById("I1"), content);
		Assertions.assertEquals(1, FLEFRecordHelper.findChildren(model.getRecordById("I1"), "note").size());
	}

	@Test
	void theEditorOfATaskStartsWithTheProposalAndSavesItWithItsRationaleAndTheRecordItIsAbout() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final FLEFModel model = model();
		final ResearchTaskRecordDialog[] dialog = new ResearchTaskRecordDialog[1];

		SwingUtilities.invokeAndWait(() -> {
			dialog[0] = ResearchTaskRecordDialog.createNew(null, model)
				.withDraft("Search the register", "high", List.of())
				.withDueDate("2027-01-31")
				.withRationale("The birth has no source")
				.withRelated(model.getRecordById("I1"));
			dialog[0].getRootPane().getDefaultButton().doClick();
		});

		Assertions.assertTrue(dialog[0].isSaved());
		final FLEFRecord task = model.getRecordsByType(ResearchTaskReader.TYPE).getFirst();
		Assertions.assertEquals("Search the register", FLEFRecordHelper.getChildValue(task, ResearchTaskReader.TAG_DESCRIPTION));
		Assertions.assertEquals("The birth has no source", FLEFRecordHelper.getChildValue(task, ResearchTaskReader.TAG_RATIONALE));
		Assertions.assertEquals("high", FLEFRecordHelper.getChildValue(task, ResearchTaskReader.TAG_PRIORITY));
		Assertions.assertEquals("2027-01-31", FLEFRecordHelper.getChildValue(task, ResearchTaskReader.TAG_DUE_DATE));
		Assertions.assertTrue(OpenTasks.list(model).getFirst().concerns("I1"));
	}

	@Test
	void closingTheEditorOfATaskWithoutConfirmingCreatesNothing() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final FLEFModel model = model();
		final ResearchTaskRecordDialog[] dialog = new ResearchTaskRecordDialog[1];

		SwingUtilities.invokeAndWait(() -> {
			dialog[0] = ResearchTaskRecordDialog.createNew(null, model)
				.withDraft("Search the register", "high", List.of());
			dialog[0].dispose();
		});

		Assertions.assertFalse(dialog[0].isSaved());
		Assertions.assertEquals(List.of(), model.getRecordsByType(ResearchTaskReader.TYPE));
	}

	@Test
	void theWindowListsTheProposalsDiscardsAndClosesWithEsc() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final FLEFModel model = model();
		final ProposalsController controller = new ProposalsController(new ProposalInbox());
		controller.install(() -> model);
		controller.submit(task("First"));
		controller.submit(task("Second"));
		final ProposalsDialog[] dialog = new ProposalsDialog[1];
		SwingUtilities.invokeAndWait(() -> dialog[0] = new ProposalsDialog(null, controller, () -> model));

		final JButton discard = button(dialog[0], "Discard");
		Assertions.assertNotNull(discard);
		Assertions.assertTrue(discard.isEnabled());
		SwingUtilities.invokeAndWait(discard::doClick);
		SwingUtilities.invokeAndWait(() -> {});

		Assertions.assertEquals(List.of("Second"), controller.pending().stream()
			.map(Proposal::title)
			.toList());
		//a proposal arriving while the window is open is listed, and the one selected stays
		controller.submit(task("Third"));
		SwingUtilities.invokeAndWait(() -> {});
		Assertions.assertTrue(button(dialog[0], "Discard").isEnabled());

		final Object binding = dialog[0].getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(GUIHelper.ESCAPE_STROKE);
		Assertions.assertNotNull(binding, "ESC is not bound");
		final Action action = dialog[0].getRootPane().getActionMap().get(binding);
		SwingUtilities.invokeAndWait(() -> action.actionPerformed(new ActionEvent(dialog[0], ActionEvent.ACTION_PERFORMED, "escape")));
		Assertions.assertFalse(dialog[0].isDisplayable());
		//closing the window does not forget what waits
		Assertions.assertEquals(2, controller.pendingCount());
	}

	@Test
	void theIndicatorShowsOnlyWhileSomethingWaits() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final FLEFModel model = model();
		final ProposalsController controller = new ProposalsController(new ProposalInbox());
		controller.install(() -> model);
		final ProposalsIndicator[] indicator = new ProposalsIndicator[1];
		SwingUtilities.invokeAndWait(() -> indicator[0] = new ProposalsIndicator(null, controller, () -> model));

		Assertions.assertFalse(indicator[0].isVisible());
		final Proposal proposal = controller.submit(task("One"));
		SwingUtilities.invokeAndWait(() -> {});
		Assertions.assertTrue(indicator[0].isVisible());
		Assertions.assertTrue(indicator[0].getText().contains("1"), indicator[0].getText());

		controller.inbox().remove(proposal.id());
		SwingUtilities.invokeAndWait(() -> {});
		Assertions.assertFalse(indicator[0].isVisible());
		indicator[0].release();
	}

}
