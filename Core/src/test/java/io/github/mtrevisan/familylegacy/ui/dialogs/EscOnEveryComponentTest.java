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
package io.github.mtrevisan.familylegacy.ui.dialogs;

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.EventReader;
import io.github.mtrevisan.familylegacy.io.model.readers.EvidenceQualifiersReader;
import io.github.mtrevisan.familylegacy.io.model.readers.IndividualReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceCitationReader;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.ui.dialogs.citations.SourceCitationDialog;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;


/** A single ESC closes the editor of a citation, whatever component of it has the focus, and without asking anything. */
class EscOnEveryComponentTest{

	private static FLEFModel model(){
		final FLEFModel model = new FLEFModel();
		model.addRecord(FLEFRecord.createMainRecord("S1", SourceReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(SourceReader.TAG_TITLE)
				.addChild(FLEFRecord.createChildWithTagAndValue(SourceReader.TAG_TITLE_VALUE, "appraisal"))));
		model.addRecord(FLEFRecord.createMainRecord("I1", IndividualReader.TYPE));
		model.addRecord(FLEFRecord.createMainRecord("E1", EventReader.TYPE)
			.addChild(FLEFRecord.createChildWithTag(SourceCitationReader.TAG_SOURCE)
				.addChild(FLEFRecord.createChildWithTagAndValue(SourceCitationReader.TAG_SOURCE, "S1"))
				.addChild(FLEFRecord.createChildWithTagAndValue(SourceCitationReader.TAG_STANCE, SourceCitationReader.STANCE_SUPPORTS))
				.addChild(FLEFRecord.createChildWithTag(EvidenceQualifiersReader.TAG_EVIDENCE)
					.addChild(FLEFRecord.createChildWithTagAndValue(EvidenceQualifiersReader.TAG_INFORMATION_TYPE, "secondary"))
					.addChild(FLEFRecord.createChildWithTagAndValue(EvidenceQualifiersReader.TAG_EVIDENCE_TYPE, "indirect")))));
		return model;
	}

	private static void collect(final Container container, final List<Component> found){
		for(final Component component : container.getComponents()){
			if(component instanceof JComponent && component.isFocusable() && component.isShowing() && component.isEnabled())
				found.add(component);
			if(component instanceof Container child)
				collect(child, found);
		}
	}

	private static SourceCitationDialog open(final FLEFModel model) throws Exception{
		final FLEFRecord citation = model.getRecordById("E1").getChildren().getFirst();
		final SourceCitationDialog[] dialog = new SourceCitationDialog[1];
		SwingUtilities.invokeAndWait(() -> {
			dialog[0] = SourceCitationDialog.createEdit(null, model, citation);
			dialog[0].setModal(false);
			dialog[0].setVisible(true);
		});
		DialogsEscapeTest.flushEventQueue();
		return dialog[0];
	}


	@Test
	void oneEscClosesTheCitationEditorFromAnyComponent() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");
		final FLEFModel model = model();

		final SourceCitationDialog probe = open(model);
		final List<Component> targets = new ArrayList<>();
		collect(probe.getContentPane(), targets);
		final int count = targets.size();
		SwingUtilities.invokeAndWait(probe::dispose);
		Assertions.assertTrue(count > 0);

		final List<String> notClosed = new ArrayList<>();
		for(int i = 0; i < count; i ++){
			final SourceCitationDialog dialog = open(model);
			final List<Component> components = new ArrayList<>();
			collect(dialog.getContentPane(), components);
			final Component target = components.get(i);
			final String name = target.getClass().getSimpleName() + "#" + i;

			final long deadline = System.currentTimeMillis() + 3_000L;
			while(KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() != target && System.currentTimeMillis() < deadline){
				SwingUtilities.invokeAndWait(() -> {
					dialog.toFront();
					target.requestFocusInWindow();
				});
				Thread.sleep(50L);
			}
			final long now = System.currentTimeMillis();
			SwingUtilities.invokeLater(() -> {
				target.dispatchEvent(new KeyEvent(target, KeyEvent.KEY_PRESSED, now, 0, KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED));
				target.dispatchEvent(new KeyEvent(target, KeyEvent.KEY_RELEASED, now + 10, 0, KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED));
			});
			final long wait = System.currentTimeMillis() + 2_000L;
			while(dialog.isDisplayable() && System.currentTimeMillis() < wait)
				Thread.sleep(25L);

			if(dialog.isDisplayable()){
				final StringBuilder asked = new StringBuilder();
				for(final Window window : Window.getWindows())
					if(window != dialog && window.isShowing() && window instanceof JDialog other && other.isModal()){
						asked.append(" [asked: ").append(other.getTitle()).append(']');
						SwingUtilities.invokeAndWait(other::dispose);
					}
				notClosed.add(name + asked);
			}
			SwingUtilities.invokeAndWait(dialog::dispose);
		}

		Assertions.assertTrue(notClosed.isEmpty(), "ESC did not close the editor with the focus on: " + notClosed);
	}

}
