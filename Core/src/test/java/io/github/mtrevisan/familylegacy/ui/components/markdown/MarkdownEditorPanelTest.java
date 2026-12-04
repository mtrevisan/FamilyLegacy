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
package io.github.mtrevisan.familylegacy.ui.components.markdown;

import io.github.mtrevisan.familylegacy.ui.helpers.ShortcutRegistry;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JEditorPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.undo.UndoManager;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;


class MarkdownEditorPanelTest{

	private static <T extends Component> List<T> find(final Container container, final Class<T> type){
		final List<T> found = new ArrayList<>();
		for(final Component component : container.getComponents()){
			if(type.isInstance(component))
				found.add(type.cast(component));
			if(component instanceof Container child)
				found.addAll(find(child, type));
		}
		return found;
	}

	private static List<JButton> buttonsOfTheToolbar(final Container panel){
		return find(find(panel, JToolBar.class).get(0), JButton.class);
	}

	/** Presses the key in the text area (as the keyboard does: through the input and the action map). */
	private static void press(final JTextArea area, final KeyStroke keyStroke){
		final Object key = area.getInputMap(JComponent.WHEN_FOCUSED)
			.get(keyStroke);
		Assertions.assertNotNull(key, "nothing is bound to " + keyStroke);
		area.getActionMap()
			.get(key)
			.actionPerformed(new ActionEvent(area, ActionEvent.ACTION_PERFORMED, null));
	}


	@Test
	void theShortcutWritesTheMarkdownAroundTheSelection(){
		final JTextArea area = new JTextArea("Ann Smith");
		new MarkdownEditorPanel(area, null);

		area.select(0, 3);
		press(area, ShortcutRegistry.MARKDOWN_BOLD.keyStroke());

		Assertions.assertEquals("**Ann** Smith", area.getText());
		Assertions.assertEquals("Ann", area.getSelectedText());

		//the same command takes it away
		press(area, ShortcutRegistry.MARKDOWN_BOLD.keyStroke());
		Assertions.assertEquals("Ann Smith", area.getText());
	}

	@Test
	void aPlainTextHasNoToolbarNoPreviewAndNoKeys(){
		final JTextArea area = new JTextArea("Ann Smith");
		final MarkdownEditorPanel panel = new MarkdownEditorPanel(area, null);
		Assertions.assertTrue(panel.isMarkdown());
		Assertions.assertEquals(1, find(panel, JTabbedPane.class).size());

		panel.setMarkdown(false);
		Assertions.assertFalse(panel.isMarkdown());
		Assertions.assertTrue(find(panel, JTabbedPane.class).isEmpty(), "no Preview tab");
		Assertions.assertFalse(find(panel, JToolBar.class).get(0).isVisible(), "no toolbar");
		Assertions.assertSame(area, panel.getTextArea());

		//the keys of Markdown do nothing: the text is the one that is typed
		area.select(0, 3);
		press(area, ShortcutRegistry.MARKDOWN_BOLD.keyStroke());
		Assertions.assertEquals("Ann Smith", area.getText());

		//and back to Markdown
		panel.setMarkdown(true);
		Assertions.assertEquals(1, find(panel, JTabbedPane.class).size());
		Assertions.assertTrue(find(panel, JToolBar.class).get(0).isVisible());
		area.select(0, 3);
		press(area, ShortcutRegistry.MARKDOWN_BOLD.keyStroke());
		Assertions.assertEquals("**Ann** Smith", area.getText());
	}

	@Test
	void aToolbarCommandIsOneStepOfUndo() throws Exception{
		final JTextArea area = new JTextArea("Ann Smith");
		new MarkdownEditorPanel(area, null);
		final UndoManager undo = new UndoManager();
		area.getDocument().addUndoableEditListener(undo);

		area.select(0, 3);
		press(area, ShortcutRegistry.MARKDOWN_BOLD.keyStroke());
		Assertions.assertEquals("**Ann** Smith", area.getText());

		undo.undo();
		Assertions.assertEquals("Ann Smith", area.getText());
		Assertions.assertFalse(undo.canUndo(), "the command must be a single step");

		undo.redo();
		Assertions.assertEquals("**Ann** Smith", area.getText());
	}

	@Test
	void theCitationButtonAsksTheSourceAndWritesTheCitation(){
		final JTextArea area = new JTextArea("Born in Rome.");
		final String[] asked = {"S12"};
		final MarkdownEditorPanel panel = new MarkdownEditorPanel(area, null, new CitationSources(){
			@Override
			public String choose(){
				return asked[0];
			}

			@Override
			public String label(final String id){
				return "Parish register";
			}
		});

		area.setCaretPosition(13);
		press(area, ShortcutRegistry.MARKDOWN_CITATION.keyStroke());
		Assertions.assertEquals("Born in Rome.[Parish register](flef:S12)", area.getText());
		//(the caret is after the link)
		Assertions.assertEquals(area.getText().length(), area.getCaretPosition());

		//no source chosen: nothing is written
		asked[0] = null;
		area.setText("x");
		press(area, ShortcutRegistry.MARKDOWN_CITATION.keyStroke());
		Assertions.assertEquals("x", area.getText());
		Assertions.assertTrue(buttonsOfTheToolbar(panel).stream().anyMatch(button -> "[@]".equals(button.getText())));
	}

	@Test
	void withNoSourcesThereIsNoCitationButton(){
		final MarkdownEditorPanel panel = new MarkdownEditorPanel(new JTextArea(), null);
		Assertions.assertTrue(buttonsOfTheToolbar(panel).stream().noneMatch(button -> "[@]".equals(button.getText())));
	}

	@Test
	void theMenuOfTheHeadingsWritesThem(){
		final JTextArea area = new JTextArea("Title");
		final MarkdownEditorPanel panel = new MarkdownEditorPanel(area, null);
		final List<javax.swing.JMenuItem> items = new ArrayList<>();
		for(final Component component : panel.getHeadingsMenu().getComponents())
			if(component instanceof javax.swing.JMenuItem item)
				items.add(item);
		Assertions.assertEquals(6, items.size());

		area.setCaretPosition(0);
		items.get(3).doClick();
		Assertions.assertEquals("#### Title", area.getText());

		items.get(5).doClick();
		Assertions.assertEquals("###### Title", area.getText());

		//the same level again takes it away
		items.get(5).doClick();
		Assertions.assertEquals("Title", area.getText());
	}

	@Test
	void theFootnoteHasItsShortcutAndItsButton(){
		final JTextArea area = new JTextArea("Born in Rome.");
		final MarkdownEditorPanel panel = new MarkdownEditorPanel(area, null);

		area.setCaretPosition(13);
		press(area, ShortcutRegistry.MARKDOWN_FOOTNOTE.keyStroke());
		Assertions.assertEquals("Born in Rome.[^1]\n\n[^1]: ", area.getText());
		Assertions.assertEquals(area.getText().length(), area.getCaretPosition());

		//(the second footnote)
		area.setCaretPosition(4);
		buttonsOfTheToolbar(panel).stream()
			.filter(button -> "[^]".equals(button.getText()))
			.findFirst()
			.orElseThrow()
			.doClick();
		Assertions.assertTrue(area.getText().startsWith("Born[^2] in Rome.[^1]"), area.getText());
		Assertions.assertTrue(area.getText().endsWith("[^1]: \n[^2]: "), area.getText());
	}

	@Test
	void theImageButtonWritesTheChosenFile(){
		final JTextArea area = new JTextArea("the house");
		final MarkdownEditorPanel panel = new MarkdownEditorPanel(area, null);
		panel.setImageChooser(() -> java.nio.file.Path.of("pics", "my house.png").toAbsolutePath());

		area.select(4, 9);
		press(area, ShortcutRegistry.MARKDOWN_IMAGE.keyStroke());
		Assertions.assertTrue(area.getText().startsWith("the ![house]("), area.getText());
		Assertions.assertTrue(area.getText().endsWith("/pics/my%20house.png)"), area.getText());
		//(the caret is after the image)
		Assertions.assertEquals(area.getText().length(), area.getCaretPosition());

		//no file chosen: nothing is written
		panel.setImageChooser(() -> null);
		area.setText("x");
		press(area, ShortcutRegistry.MARKDOWN_IMAGE.keyStroke());
		Assertions.assertEquals("x", area.getText());
	}

	@Test
	void withMediaInTheFileTheImageButtonOffersTheTreeOrAFile(){
		final JTextArea area = new JTextArea("");
		final MarkdownEditorPanel panel = new MarkdownEditorPanel(area, null, new CitationSources(){
			@Override
			public String choose(){
				return null;
			}

			@Override
			public String label(final String id){
				return "The house";
			}

			@Override
			public String chooseMedia(){
				return "M1";
			}
		});
		panel.setImageChooser(() -> java.nio.file.Path.of("pics", "a b.png").toAbsolutePath());
		final List<javax.swing.JMenuItem> items = new ArrayList<>();
		for(final Component component : panel.getImageMenu().getComponents())
			if(component instanceof javax.swing.JMenuItem item)
				items.add(item);
		Assertions.assertEquals(2, items.size());

		//the media record: a link to it, as the reports and the merge know
		items.get(0).doClick();
		Assertions.assertEquals("![The house](flef:M1)", area.getText());

		//a file of this computer
		area.setText("");
		items.get(1).doClick();
		Assertions.assertTrue(area.getText().startsWith("![a b]("), area.getText());
		Assertions.assertTrue(area.getText().endsWith("/pics/a%20b.png)"), area.getText());
	}

	@Test
	void nothingChosenInTheTreeWritesNothing(){
		final JTextArea area = new JTextArea("x");
		final MarkdownEditorPanel panel = new MarkdownEditorPanel(area, null, new CitationSources(){
			@Override
			public String choose(){
				return null;
			}

			@Override
			public String label(final String id){
				return null;
			}
		});
		for(final Component component : panel.getImageMenu().getComponents())
			if(component instanceof javax.swing.JMenuItem item){
				item.doClick();
				break;
			}

		Assertions.assertEquals("x", area.getText());
	}

	@Test
	void theImageWithNothingSelectedTakesTheNameOfTheFile(){
		final JTextArea area = new JTextArea("");
		final MarkdownEditorPanel panel = new MarkdownEditorPanel(area, null);
		panel.setImageChooser(() -> java.nio.file.Path.of("pics", "house.png").toAbsolutePath());

		press(area, ShortcutRegistry.MARKDOWN_IMAGE.keyStroke());
		Assertions.assertTrue(area.getText().startsWith("![house]("), area.getText());
		Assertions.assertEquals("house", area.getSelectedText());
	}

	@Test
	void theRuleHasItsShortcutAndItsButton(){
		final JTextArea area = new JTextArea("one");
		final MarkdownEditorPanel panel = new MarkdownEditorPanel(area, null);

		area.setCaretPosition(3);
		press(area, ShortcutRegistry.MARKDOWN_RULE.keyStroke());
		Assertions.assertEquals("one\n\n---\n", area.getText());
		Assertions.assertEquals(area.getText().length(), area.getCaretPosition());

		area.setText("");
		buttonsOfTheToolbar(panel).stream()
			.filter(button -> "—".equals(button.getText()))
			.findFirst()
			.orElseThrow()
			.doClick();
		Assertions.assertEquals("---\n", area.getText());
	}

	@Test
	void theTaskListHasItsShortcutAndItsButton(){
		final JTextArea area = new JTextArea("one");
		final MarkdownEditorPanel panel = new MarkdownEditorPanel(area, null);

		area.setCaretPosition(0);
		press(area, ShortcutRegistry.MARKDOWN_TASK.keyStroke());
		Assertions.assertEquals("- [ ] one", area.getText());

		buttonsOfTheToolbar(panel).stream()
			.filter(button -> "[x]".equals(button.getText()))
			.findFirst()
			.orElseThrow()
			.doClick();
		Assertions.assertEquals("one", area.getText());
	}

	@Test
	void strikethroughHasItsShortcutAndItsButton(){
		final JTextArea area = new JTextArea("Ann Smith");
		final MarkdownEditorPanel panel = new MarkdownEditorPanel(area, null);

		area.select(0, 3);
		press(area, ShortcutRegistry.MARKDOWN_STRIKETHROUGH.keyStroke());
		Assertions.assertEquals("~~Ann~~ Smith", area.getText());
		Assertions.assertEquals("Ann", area.getSelectedText());

		buttonsOfTheToolbar(panel).stream()
			.filter(button -> "S".equals(button.getText()))
			.findFirst()
			.orElseThrow()
			.doClick();
		Assertions.assertEquals("Ann Smith", area.getText());
	}

	@Test
	void theButtonDoesTheSameAsTheShortcut(){
		final JTextArea area = new JTextArea("one\ntwo");
		final MarkdownEditorPanel panel = new MarkdownEditorPanel(area, null);

		area.select(0, area.getText().length());
		final JButton bullets = buttonsOfTheToolbar(panel).stream()
			.filter(button -> "•".equals(button.getText()))
			.findFirst()
			.orElseThrow();
		bullets.doClick();

		Assertions.assertEquals("- one\n- two", area.getText());
		//(the buttons do not take the focus from the text)
		Assertions.assertFalse(bullets.isFocusable());
	}

	@Test
	void aButtonOnAnEmptyLineLeavesTheCaretAfterTheMarkerToGoOnWriting(){
		final JTextArea area = new JTextArea("");
		final MarkdownEditorPanel panel = new MarkdownEditorPanel(area, null);

		for(final String label : new String[]{"“", "•", "1."}){
			area.setText("");
			buttonsOfTheToolbar(panel).stream()
				.filter(button -> label.equals(button.getText()))
				.findFirst()
				.orElseThrow()
				.doClick();

			Assertions.assertEquals(area.getText().length(), area.getCaretPosition(), label + " in " + area.getText());
			Assertions.assertNull(area.getSelectedText(), label);
		}
		//(and the heading of the menu)
		area.setText("");
		for(final Component component : panel.getHeadingsMenu().getComponents())
			if(component instanceof javax.swing.JMenuItem item && item.getText().endsWith("2")){
				item.doClick();
				break;
			}
		Assertions.assertEquals(area.getText().length(), area.getCaretPosition(), "H2 in " + area.getText());
		Assertions.assertNull(area.getSelectedText(), "H2");

		//the marker is there, and what is typed goes after it
		area.setText("");
		buttonsOfTheToolbar(panel).stream()
			.filter(button -> "“".equals(button.getText()))
			.findFirst()
			.orElseThrow()
			.doClick();
		Assertions.assertEquals("> ", area.getText());
	}

	@Test
	void enterGoesOnWithTheListAndAPlainLineIsLeftToTheTextArea(){
		final JTextArea area = new JTextArea("- one");
		new MarkdownEditorPanel(area, null);

		area.setCaretPosition(area.getText().length());
		press(area, KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));
		Assertions.assertEquals("- one\n- ", area.getText());

		//an empty item ends the list
		press(area, KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));
		Assertions.assertEquals("- one\n", area.getText());

		//and a plain line has the Enter of the text area
		area.setText("plain");
		area.setCaretPosition(5);
		press(area, KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));
		Assertions.assertEquals("plain\n", area.getText());
	}

	@Test
	void tabIndentsAListItemAndInsertsATabElsewhere(){
		final JTextArea area = new JTextArea("- one\n- two");
		new MarkdownEditorPanel(area, null);

		area.setCaretPosition(area.getText().length());
		press(area, ShortcutRegistry.MARKDOWN_INDENT.keyStroke());
		Assertions.assertEquals("- one\n  - two", area.getText());

		press(area, ShortcutRegistry.MARKDOWN_OUTDENT.keyStroke());
		Assertions.assertEquals("- one\n- two", area.getText());

		area.setText("plain");
		area.setCaretPosition(0);
		press(area, ShortcutRegistry.MARKDOWN_INDENT.keyStroke());
		Assertions.assertEquals("\tplain", area.getText());
	}

	@Test
	void aTextAreaThatCannotBeEditedIsLeftAlone(){
		final JTextArea area = new JTextArea("Ann");
		final MarkdownEditorPanel panel = new MarkdownEditorPanel(area, null);

		area.setEditable(false);
		area.select(0, 3);
		press(area, ShortcutRegistry.MARKDOWN_BOLD.keyStroke());

		Assertions.assertEquals("Ann", area.getText());
		Assertions.assertTrue(buttonsOfTheToolbar(panel).stream().noneMatch(Component::isEnabled));
	}

	@Test
	void theLinkToARecordOffersTheChoice(){
		final JTextArea area = new JTextArea("Ann");
		final int[] offers = {0};
		new MarkdownEditorPanel(area, () -> offers[0] ++);

		area.select(0, 3);
		press(area, ShortcutRegistry.MARKDOWN_RECORD_LINK.keyStroke());

		Assertions.assertEquals("[Ann](flef:", area.getText());
		Assertions.assertEquals(1, offers[0]);
	}

	@Test
	void withNoRecordsToLinkThereIsNoButtonForIt(){
		final MarkdownEditorPanel without = new MarkdownEditorPanel(new JTextArea(), null);
		final MarkdownEditorPanel with = new MarkdownEditorPanel(new JTextArea(), () -> {});

		Assertions.assertEquals(buttonsOfTheToolbar(with).size() - 1, buttonsOfTheToolbar(without).size());
	}

	@Test
	void thePreviewShowsTheTextAsItWillBeInAReport(){
		final JTextArea area = new JTextArea("# Title\n\nsome **bold** text");
		final MarkdownEditorPanel panel = new MarkdownEditorPanel(area, null);

		final JTabbedPane tabs = find(panel, JTabbedPane.class).get(0);
		tabs.setSelectedIndex(1);

		final String html = find(panel, JEditorPane.class).get(0)
			.getText();
		Assertions.assertTrue(html.contains("Title"));
		Assertions.assertTrue(html.contains("<b>"), html);
		//(the text itself is not changed by showing it)
		Assertions.assertEquals("# Title\n\nsome **bold** text", area.getText());

		//asking for the focus (a validation error does) brings back the editor
		panel.requestFocusInWindow();
		Assertions.assertEquals(0, tabs.getSelectedIndex());
	}

}
