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

import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.search.SearchMode;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.lang.reflect.InvocationTargetException;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;


/**
 * The commands of the menu bar are found by the palette of the Research Assistant: by their words and by the menus they are in, with
 * their shortcut; only the ones that can be chosen, and only while something is typed.
 */
class PaletteMenuCommandsTest{

	private static JFrame frame(final AtomicInteger opened){
		final JFrame frame = new JFrame();
		final JMenuBar bar = new JMenuBar();
		final JMenu file = new JMenu("File");
		final JMenuItem open = new JMenuItem("Open...");
		open.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_O, InputEvent.CTRL_DOWN_MASK));
		open.addActionListener(e -> opened.incrementAndGet());
		file.add(open);
		file.addSeparator();
		final JMenuItem disabled = new JMenuItem("Print");
		disabled.setEnabled(false);
		file.add(disabled);
		final JMenu tools = new JMenu("Tools");
		final JMenu more = new JMenu("More");
		more.add(new JMenuItem("Check for Updates"));
		tools.add(more);
		bar.add(file);
		bar.add(tools);
		frame.setJMenuBar(bar);
		return frame;
	}

	private static void onEventDispatchThread(final Runnable check) throws InterruptedException, InvocationTargetException{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The dialogs need a display");

		try{
			SwingUtilities.invokeAndWait(check);
		}
		catch(final InvocationTargetException ite){
			if(ite.getCause() instanceof AssertionError ae)
				throw ae;
			throw ite;
		}
	}


	@Test
	void theCommandsAreReadWithTheirMenusAndShortcut() throws Exception{
		onEventDispatchThread(() -> {
			final List<MenuCommands.Entry> commands = MenuCommands.of(frame(new AtomicInteger()));

			//the separators and the disabled commands are not there, the nested menus are in the path, the dots are not in the title
			Assertions.assertEquals(List.of("File > Open", "Tools > More > Check for Updates"),
				commands.stream().map(MenuCommands.Entry::fullPath).toList());
			Assertions.assertEquals("Ctrl+O", commands.getFirst().shortcut());
		});
	}

	@Test
	void aWindowWithoutMenuBarHasNoCommands() throws Exception{
		onEventDispatchThread(() -> Assertions.assertTrue(MenuCommands.of(new JFrame()).isEmpty()));
	}

	@Test
	void theQueryMatchesTheCommandAndItsMenus() throws Exception{
		onEventDispatchThread(() -> {
			final List<MenuCommands.Entry> commands = MenuCommands.of(frame(new AtomicInteger()));

			Assertions.assertEquals(List.of("File > Open"), names(ResearchAssistantService.searchMenu("file open", EnumSet.noneOf(SearchMode.class), commands)));
			Assertions.assertEquals(List.of("Tools > More > Check for Updates"),
				names(ResearchAssistantService.searchMenu("updates", EnumSet.noneOf(SearchMode.class), commands)));
			//the first letters of the words
			Assertions.assertEquals(List.of("Tools > More > Check for Updates"),
				names(ResearchAssistantService.searchMenu("cfu", EnumSet.noneOf(SearchMode.class), commands)));
			//nothing typed: nothing listed
			Assertions.assertTrue(ResearchAssistantService.searchMenu("", EnumSet.noneOf(SearchMode.class), commands).isEmpty());
		});
	}

	@Test
	void thePaletteListsTheCommandsOfItsWindowAndChoosingOneRunsIt() throws Exception{
		final AtomicInteger opened = new AtomicInteger();
		onEventDispatchThread(() -> {
			final ResearchAssistantPalette palette = new ResearchAssistantPalette(new ResearchAssistantService(),
				new SwingAssistantContext(frame(opened), null, new FLEFModel()));

			Assertions.assertFalse(palette.rows().stream().anyMatch(r -> r.contains("File > Open")), palette.rows().toString());

			palette.type("open");
			Assertions.assertTrue(palette.rows().contains("File > Open"), palette.rows().toString());
			palette.select(palette.rows().indexOf("File > Open"));
			Assertions.assertTrue(palette.detail().contains("Ctrl+O"), palette.detail());

			palette.runSelectedRow();
		});
		//the command is run once the palette is closed, after what was already waiting on the event dispatch thread
		onEventDispatchThread(() -> Assertions.assertEquals(1, opened.get()));
	}

	@Test
	void theHelpPagesAndTheirHeadingsAreFound() throws Exception{
		onEventDispatchThread(() -> {
			final List<io.github.mtrevisan.familylegacy.ui.dialogs.help.HelpTopics.Entry> entries =
				io.github.mtrevisan.familylegacy.ui.dialogs.help.HelpTopics.entries(Locale.ENGLISH);

			//a heading of the assistant page, found by its words
			final var found = ResearchAssistantService.searchHelp("ignore findings", EnumSet.noneOf(SearchMode.class), entries);
			Assertions.assertTrue(found.stream().anyMatch(e -> e.location().startsWith("assistant.md#")), found.toString());
			//a page, found by its title
			Assertions.assertTrue(ResearchAssistantService.searchHelp("research assistant", EnumSet.noneOf(SearchMode.class), entries).stream()
				.anyMatch(e -> e.location().equals("assistant.md")));
			Assertions.assertTrue(ResearchAssistantService.searchHelp("", EnumSet.noneOf(SearchMode.class), entries).isEmpty());

			final ResearchAssistantPalette palette = new ResearchAssistantPalette(new ResearchAssistantService(),
				new SwingAssistantContext(null, null, new FLEFModel()));
			palette.type("ignore");
			Assertions.assertTrue(palette.rows().stream().anyMatch(r -> r.startsWith("help:assistant.md#")), palette.rows().toString());
		});
	}

	private static List<String> names(final List<MenuCommands.Entry> entries){
		return entries.stream().map(MenuCommands.Entry::fullPath).toList();
	}

}
