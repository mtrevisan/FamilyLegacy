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

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.ui.helpers.ShortcutRegistry;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.ActionMap;
import javax.swing.Icon;
import javax.swing.InputMap;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JEditorPane;
import javax.swing.JFileChooser;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.event.HyperlinkEvent;
import javax.swing.event.UndoableEditEvent;
import javax.swing.event.UndoableEditListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.text.AbstractDocument;
import javax.swing.text.BadLocationException;
import javax.swing.text.JTextComponent;
import javax.swing.undo.CompoundEdit;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.TextAttribute;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.Supplier;


/**
 * A text area in which Markdown is written, with a toolbar of formatting commands (bold, italic, headings, lists, quote, code, links), the
 * keyboard shortcuts of the same commands, Enter that goes on with a list, Tab that indents an item of a list, and a second tab that shows
 * the text as a report will.
 * <p>
 * The text area is the one that was given (it keeps its binding, its undo and its link assistant): this panel only puts it in a tab with a
 * toolbar above it.
 */
public class MarkdownEditorPanel extends JPanel{

	private static final Logger LOGGER = LoggerFactory.getLogger(MarkdownEditorPanel.class);

	/** The headings that are in a menu, not buttons: all of them, from the 1st to the 6th. */
	private static final int FIRST_MENU_HEADING = 1;
	private static final int MAX_HEADING = 6;

	private final JTextComponent textArea;
	private final JTabbedPane tabs = new JTabbedPane(JTabbedPane.BOTTOM);
	private final JEditorPane preview = new JEditorPane();
	private final JToolBar toolBar = new JToolBar();
	private final JPanel editPanel = new JPanel(new BorderLayout());
	private final JScrollPane previewScroll;
	/** Whether the text is Markdown: if not it is plain text (no toolbar, no preview, no keys of the list), exactly as it is typed. */
	private boolean markdown = true;
	private final List<JButton> buttons = new ArrayList<>();
	private final JPopupMenu headingsMenu = new JPopupMenu();
	private final JPopupMenu imageMenu = new JPopupMenu();
	/** The sources the text can cite, or {@code null}. */
	private final CitationSources sources;
	/** Where the user chose the last image from. */
	private static File lastImageFolder;
	private Supplier<Path> imageChooser = this::chooseImage;
	/** Opens a recording at a time, or {@code null}. */
	private DoubleConsumer timecodePlayer;


	/**
	 * @param textArea	The text area to write in.
	 * @param recordLinkOffer	What to do after {@code [text](flef:} is written (offer to choose the record), or {@code null} if no record can be
	 * 	linked (the button is not shown).
	 */
	public MarkdownEditorPanel(final JTextComponent textArea, final Runnable recordLinkOffer){
		this(textArea, recordLinkOffer, null);
	}

	/**
	 * @param sources	The sources the text can cite (a link to the record of the source), or {@code null} if none can (the button is not shown).
	 */
	public MarkdownEditorPanel(final JTextComponent textArea, final Runnable recordLinkOffer, final CitationSources sources){
		super(new BorderLayout());

		this.textArea = textArea;
		this.sources = sources;


		toolBar.setFloatable(false);
		toolBar.setRollover(true);
		toolBar.setName(I18N.t("text.markdown.toolbar"));
		addHeadingsMenu();
		toolBar.addSeparator();
		addCommand("B", Font.BOLD, ShortcutRegistry.MARKDOWN_BOLD,
			() -> MarkdownFormatter.toggleWrap(text(), selectionStart(), selectionEnd(), "**"));
		addCommand("I", Font.ITALIC, ShortcutRegistry.MARKDOWN_ITALIC,
			() -> MarkdownFormatter.toggleWrap(text(), selectionStart(), selectionEnd(), "*"));
		addCommand("S", null, ShortcutRegistry.MARKDOWN_STRIKETHROUGH,
			() -> MarkdownFormatter.toggleWrap(text(), selectionStart(), selectionEnd(), "~~"));
		final JButton strike = buttons.getLast();
		strike.setFont(strike.getFont().deriveFont(Map.of(TextAttribute.STRIKETHROUGH, TextAttribute.STRIKETHROUGH_ON)));
		addCommand("</>", null, ShortcutRegistry.MARKDOWN_CODE,
			() -> MarkdownFormatter.toggleCode(text(), selectionStart(), selectionEnd()));
		toolBar.addSeparator();
		addCommand("•", null, ShortcutRegistry.MARKDOWN_BULLET,
			() -> MarkdownFormatter.toggleLines(text(), selectionStart(), selectionEnd(), MarkdownFormatter.LineKind.BULLET));
		addCommand("[x]", null, ShortcutRegistry.MARKDOWN_TASK,
			() -> MarkdownFormatter.toggleLines(text(), selectionStart(), selectionEnd(), MarkdownFormatter.LineKind.TASK));
		addCommand("1.", null, ShortcutRegistry.MARKDOWN_NUMBERED,
			() -> MarkdownFormatter.toggleLines(text(), selectionStart(), selectionEnd(), MarkdownFormatter.LineKind.NUMBERED));
		addCommand("“", null, ShortcutRegistry.MARKDOWN_QUOTE,
			() -> MarkdownFormatter.toggleLines(text(), selectionStart(), selectionEnd(), MarkdownFormatter.LineKind.QUOTE));
		addCommand("—", null, ShortcutRegistry.MARKDOWN_RULE,
			() -> MarkdownFormatter.rule(text(), selectionStart(), selectionEnd()));
		addTableCommand();
		addImageCommand();
		addCommand("[^]", null, ShortcutRegistry.MARKDOWN_FOOTNOTE,
			() -> MarkdownFormatter.footnote(text(), selectionStart(), selectionEnd()));
		toolBar.addSeparator();
		addCommand("[ ]( )", null, ShortcutRegistry.MARKDOWN_LINK,
			() -> MarkdownFormatter.link(text(), selectionStart(), selectionEnd()));
		if(recordLinkOffer != null)
			addCommand("[ ](flef:)", null, ShortcutRegistry.MARKDOWN_RECORD_LINK,
				() -> MarkdownFormatter.recordLink(text(), selectionStart(), selectionEnd(), "flef:"), recordLinkOffer);

		if(sources != null)
			addAction("[@]", null, ShortcutRegistry.MARKDOWN_CITATION, invoker -> {
				final String id = sources.choose();
				if(id != null){
					final String label = sources.label(id);
					apply(MarkdownFormatter.citation(text(), selectionStart(), selectionEnd(), id, (label != null? label: id)));
				}
			});

		//Tab and Shift+Tab move an item of a list, Enter goes on with the list (the keys do what they always did anywhere else)
		installListKeys();

		//(a plain scroll pane: its height is the one of the rows of the text area, and the lines wrap at its width)
		final JScrollPane editScroll = new JScrollPane(textArea);
		editPanel.add(toolBar, BorderLayout.NORTH);
		editPanel.add(editScroll, BorderLayout.CENTER);

		preview.setContentType("text/html");
		preview.setEditable(false);
		//(a number of a footnote goes to the note, and the sign at the end of the note goes back)
		preview.addHyperlinkListener(e -> {
			if(e.getEventType() != HyperlinkEvent.EventType.ACTIVATED || e.getDescription() == null)
				return;

			if(e.getDescription().startsWith("#"))
				preview.scrollToReference(e.getDescription().substring(1));
			else if(e.getDescription().startsWith(MarkdownToHtml.TIME_SCHEME) && timecodePlayer != null){
				//(a time of a recording opens it at that time)
				try{
					timecodePlayer.accept(Double.parseDouble(e.getDescription().substring(MarkdownToHtml.TIME_SCHEME.length())));
				}
				catch(final NumberFormatException nfe){
					LOGGER.debug("Not a time: {}", e.getDescription(), nfe);
				}
			}
		});
		//Ctrl+click on a sentence of the text opens the recording at the time written before it
		textArea.addMouseListener(new MouseAdapter(){
			@Override
			public void mouseClicked(final MouseEvent e){
				if(timecodePlayer == null || e.getButton() != MouseEvent.BUTTON1 || !(e.isControlDown() || e.isMetaDown()))
					return;

				final double seconds = Timecode.at(text(), Math.max(0, textArea.viewToModel2D(e.getPoint())));
				if(!Double.isNaN(seconds))
					timecodePlayer.accept(seconds);
			}
		});
		previewScroll = new JScrollPane(preview);
		//(the preview takes the room of the editor, whatever the text)
		previewScroll.setPreferredSize(editPanel.getPreferredSize());

		tabs.addTab(I18N.t("text.markdown.edit"), editPanel);
		tabs.addTab(I18N.t("text.markdown.preview"), previewScroll);
		tabs.setToolTipTextAt(1, I18N.t("text.markdown.preview.tooltip"));
		tabs.addChangeListener(e -> {
			if(tabs.getSelectedIndex() == 1)
				showPreview();
			else
				textArea.requestFocusInWindow();
		});
		add(tabs, BorderLayout.CENTER);

		//the commands are available as long as the text can be written
		updateEnabled();
		textArea.addPropertyChangeListener("editable", e -> updateEnabled());
	}


	/**
	 * Tells whether the text is Markdown. If it is not (e.g. the transcription of a source: the marks of Markdown would change it) the panel
	 * is only the text area, with no toolbar, no preview and none of the keys of Markdown.
	 *
	 * @param markdown	{@code true} for Markdown (the default), {@code false} for plain text.
	 */
	public void setMarkdown(final boolean markdown){
		if(this.markdown == markdown)
			return;

		this.markdown = markdown;
		removeAll();
		if(markdown){
			tabs.insertTab(I18N.t("text.markdown.edit"), null, editPanel, null, 0);
			tabs.setSelectedIndex(0);
			add(tabs, BorderLayout.CENTER);
		}
		else{
			tabs.remove(editPanel);
			add(editPanel, BorderLayout.CENTER);
		}
		toolBar.setVisible(markdown);
		updateEnabled();
		revalidate();
		repaint();
	}

	/** @return	whether the text is Markdown (see {@link #setMarkdown(boolean)}). */
	public boolean isMarkdown(){
		return markdown;
	}

	/** @return	the text area the panel writes in. */
	public JTextComponent getTextArea(){
		return textArea;
	}

	/** Shows the tab where the text is written (the one a validation error points to). */
	public void showEditor(){
		tabs.setSelectedIndex(0);
	}

	/** The focus goes to the text, whatever tab is shown. */
	@Override
	public boolean requestFocusInWindow(){
		showEditor();
		return textArea.requestFocusInWindow();
	}

	/** The tooltip of the text (the label of the field shows it). */
	@Override
	public String getToolTipText(){
		return textArea.getToolTipText();
	}

	private void updateEnabled(){
		final boolean enabled = textArea.isEditable();
		for(final JButton button : buttons)
			button.setEnabled(enabled);
	}

	/**
	 * Makes a time of a recording written in the text ({@code [00:12:30]}, see {@link Timecode}) open the recording at that time: Ctrl+click
	 * on the sentence that follows it in the editor, a click on the time in the Preview.
	 *
	 * @param player	Opens the recording at a time (seconds), or {@code null} to do nothing (the default).
	 */
	public void setTimecodePlayer(final DoubleConsumer player){
		timecodePlayer = player;
	}

	private void showPreview(){
		preview.setText(MarkdownToHtml.document(text(), (sources != null? sources::mediaAddress: null), timecodePlayer != null));
		preview.setCaretPosition(0);
	}

	private String text(){
		//(the text of the document: the area may show a placeholder, that is not the text)
		try{
			return textArea.getDocument()
				.getText(0, textArea.getDocument().getLength());
		}
		catch(final BadLocationException ignored){
			return textArea.getText();
		}
	}

	private int selectionStart(){
		return Math.min(textArea.getSelectionStart(), textArea.getSelectionEnd());
	}

	private int selectionEnd(){
		return Math.max(textArea.getSelectionStart(), textArea.getSelectionEnd());
	}

	private void addCommand(final String label, final Integer fontStyle, final ShortcutRegistry.ShortcutDefinition shortcut,
			final Supplier<MarkdownFormatter.Edit> command){
		addCommand(label, fontStyle, shortcut, command, null);
	}

	private void addCommand(final String label, final Integer fontStyle, final ShortcutRegistry.ShortcutDefinition shortcut,
			final Supplier<MarkdownFormatter.Edit> command, final Runnable after){
		addAction(label, fontStyle, shortcut, button -> {
			apply(command.get());
			if(after != null)
				after.run();
		});
	}

	/**
	 * The button of the headings (the 1st to the 6th: a toolbar with a button for each would be too long): it
	 * opens a menu under it. They have no key: a heading is written as {@code #} to {@code ######}, as any other.
	 */
	private void addHeadingsMenu(){
		for(int level = FIRST_MENU_HEADING; level <= MAX_HEADING; level ++){
			final int headingLevel = level;
			final JMenuItem item = new JMenuItem(I18N.t("shortcut.markdown.heading." + level));
			item.addActionListener(e -> apply(MarkdownFormatter.toggleHeading(text(), selectionStart(), selectionEnd(), headingLevel)));
			headingsMenu.add(item);
		}

		final JButton button = new JButton("H…");
		button.setFocusable(false);
		button.setMargin(new Insets(2, 6, 2, 6));
		button.setToolTipText(I18N.t("text.markdown.headings_more"));
		button.getAccessibleContext()
			.setAccessibleName(I18N.t("text.markdown.headings_more"));
		button.addActionListener(e -> {
			if(textArea.isEditable())
				headingsMenu.show(button, 0, button.getHeight());
		});
		toolBar.add(button);
		buttons.add(button);
	}

	/** @return	the menu of the headings 1 to 6. */
	JPopupMenu getHeadingsMenu(){
		return headingsMenu;
	}

	/** The command that asks the size of the table: a grid under the button, then the table is written. */
	private void addTableCommand(){
		final JButton button = addAction(StringUtils.EMPTY, null, ShortcutRegistry.MARKDOWN_TABLE,
			invoker -> TableSizePicker.show(invoker, (rows, columns) -> apply(MarkdownFormatter.table(text(), selectionStart(), selectionEnd(), rows, columns))));
		button.setIcon(new DrawnIcon(DrawnIcon.Shape.GRID));
	}

	/**
	 * The command of the image: a menu under the button with the two ways to have one (a media record of the tree, written as
	 * {@code ![description](flef:M12)}, that follows the record when the files are merged and that the reports know; or a file of this computer, written
	 * as {@code ![name](path)}); with no media in the file, the file chooser straight.
	 */
	private void addImageCommand(){
		final JMenuItem record = new JMenuItem(I18N.t("text.markdown.image.from_tree"));
		record.addActionListener(e -> insertMediaRecord());
		final JMenuItem file = new JMenuItem(I18N.t("text.markdown.image.from_file"));
		file.addActionListener(e -> insertImageFile());
		imageMenu.add(record);
		imageMenu.add(file);

		final JButton button = addAction(StringUtils.EMPTY, null, ShortcutRegistry.MARKDOWN_IMAGE, invoker -> {
			if(sources != null)
				imageMenu.show(invoker, 0, invoker.getHeight());
			else
				insertImageFile();
		});
		button.setIcon(new DrawnIcon(DrawnIcon.Shape.PICTURE));
	}

	/** @return	the menu of the image: the media records of the tree, a file. */
	JPopupMenu getImageMenu(){
		return imageMenu;
	}

	private void insertMediaRecord(){
		if(sources == null)
			return;

		final String id = sources.chooseMedia();
		if(id == null)
			return;

		final String label = sources.label(id);
		apply(MarkdownFormatter.image(text(), selectionStart(), selectionEnd(), (label != null? label: id), "flef:" + id));
	}

	private void insertImageFile(){
		final Path file = imageChooser.get();
		if(file == null)
			return;

		final String name = file.getFileName()
			.toString();
		final int dot = name.lastIndexOf('.');
		apply(MarkdownFormatter.image(text(), selectionStart(), selectionEnd(), (dot > 0? name.substring(0, dot): name),
			MarkdownFormatter.imageAddress(file.toAbsolutePath().toString())));
	}

	/** Takes the place of the file chooser (a test has no one to choose). */
	void setImageChooser(final Supplier<Path> chooser){
		imageChooser = chooser;
	}

	private Path chooseImage(){
		final JFileChooser chooser = new JFileChooser(lastImageFolder);
		chooser.setDialogTitle(I18N.t("text.markdown.image.choose"));
		final FileNameExtensionFilter images = new FileNameExtensionFilter(I18N.t("text.markdown.image.filter"),
			"png", "jpg", "jpeg", "gif", "bmp", "webp", "svg");
		chooser.addChoosableFileFilter(images);
		chooser.setFileFilter(images);
		if(chooser.showOpenDialog(SwingUtilities.getWindowAncestor(this)) != JFileChooser.APPROVE_OPTION)
			return null;

		final Path file = chooser.getSelectedFile()
			.toPath();
		lastImageFolder = file.getParent() != null? file.getParent().toFile(): null;
		return file;
	}

	/**
	 * Adds a button (and the key) that runs a command.
	 *
	 * @param command	What to do when the button is pressed (or the key), given the button.
	 * @return	The button.
	 */
	private JButton addAction(final String label, final Integer fontStyle, final ShortcutRegistry.ShortcutDefinition shortcut,
			final Consumer<JButton> command){
		final JButton[] holder = new JButton[1];
		//what the key did before: in a field that is not Markdown (or is read only) the key is still that, not a key that does nothing
		final Object previousKey = textArea.getInputMap(JComponent.WHEN_FOCUSED)
			.get(shortcut.keyStroke());
		final Action previous = (previousKey != null? textArea.getActionMap().get(previousKey): null);
		final Action action = new AbstractAction(label){
			@Override
			public void actionPerformed(final ActionEvent e){
				if(!markdown || !textArea.isEditable()){
					if(previous != null && e.getSource() == textArea)
						previous.actionPerformed(e);
					return;
				}

				command.accept(holder[0]);
			}
		};

		final JButton button = new JButton(action);
		holder[0] = button;
		button.setFocusable(false);
		button.setMargin(new Insets(2, 6, 2, 6));
		if(fontStyle != null)
			button.setFont(button.getFont().deriveFont(fontStyle));
		button.setToolTipText(shortcut.action() + " (" + shortcut.displayKeys() + ")");
		button.getAccessibleContext()
			.setAccessibleName(shortcut.action());
		toolBar.add(button);
		buttons.add(button);

		//the same command from the keyboard
		final Object key = "markdown." + shortcut.action();
		textArea.getInputMap(JComponent.WHEN_FOCUSED)
			.put(shortcut.keyStroke(), key);
		textArea.getActionMap()
			.put(key, action);
		return button;
	}

	/** The icon of a button that has no letter to show (a letter would depend on the font): a small drawing. */
	private static final class DrawnIcon implements Icon{

		private enum Shape{
			GRID, PICTURE
		}

		private static final int SIZE = 14;

		private final Shape shape;


		DrawnIcon(final Shape shape){
			this.shape = shape;
		}

		@Override
		public void paintIcon(final Component component, final Graphics graphics, final int x, final int y){
			graphics.setColor(component.isEnabled()? component.getForeground(): java.awt.Color.GRAY);
			graphics.drawRect(x, y, SIZE - 1, SIZE - 1);
			if(shape == Shape.GRID){
				graphics.drawLine(x, y + SIZE / 3, x + SIZE - 1, y + SIZE / 3);
				graphics.drawLine(x, y + 2 * SIZE / 3, x + SIZE - 1, y + 2 * SIZE / 3);
				graphics.drawLine(x + SIZE / 2, y, x + SIZE / 2, y + SIZE - 1);
			}
			else{
				//a sun and two hills
				graphics.fillOval(x + 9, y + 2, 3, 3);
				graphics.drawLine(x + 1, y + SIZE - 2, x + 5, y + 6);
				graphics.drawLine(x + 5, y + 6, x + 8, y + SIZE - 2);
				graphics.drawLine(x + 7, y + 9, x + 10, y + 7);
				graphics.drawLine(x + 10, y + 7, x + SIZE - 2, y + SIZE - 2);
			}
		}

		@Override
		public int getIconWidth(){
			return SIZE;
		}

		@Override
		public int getIconHeight(){
			return SIZE;
		}

	}

	private void installListKeys(){
		final InputMap inputMap = textArea.getInputMap(JComponent.WHEN_FOCUSED);
		final ActionMap actionMap = textArea.getActionMap();

		bindKey(inputMap, actionMap, KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "markdown.enter", () -> {
			if(textArea.getSelectionStart() != textArea.getSelectionEnd())
				return false;

			final MarkdownFormatter.Edit edit = MarkdownFormatter.continueList(text(), textArea.getCaretPosition());
			if(edit == null)
				return false;

			apply(edit);
			return true;
		}, null);
		bindKey(inputMap, actionMap, ShortcutRegistry.MARKDOWN_INDENT.keyStroke(), "markdown.indent",
			() -> shift(true), null);
		bindKey(inputMap, actionMap, ShortcutRegistry.MARKDOWN_OUTDENT.keyStroke(), "markdown.outdent",
			() -> shift(false), textArea::transferFocusBackward);
	}

	private boolean shift(final boolean indent){
		final MarkdownFormatter.Edit edit = MarkdownFormatter.shiftList(text(), selectionStart(), selectionEnd(), indent);
		if(edit == null)
			return false;

		apply(edit);
		return true;
	}

	/**
	 * Takes a key: the command, if it does something (returns {@code true}), or what the key did before (or the fallback, if the key did
	 * nothing).
	 */
	private void bindKey(final InputMap inputMap, final ActionMap actionMap, final KeyStroke keyStroke, final String name,
			final Supplier<Boolean> command, final Runnable fallback){
		final Object previousKey = inputMap.get(keyStroke);
		final Action previous = (previousKey != null? actionMap.get(previousKey): null);
		inputMap.put(keyStroke, name);
		actionMap.put(name, new AbstractAction(){
			@Override
			public void actionPerformed(final ActionEvent e){
				if(!markdown || !textArea.isEditable() || !command.get()){
					if(previous != null)
						previous.actionPerformed(e);
					else if(fallback != null)
						fallback.run();
				}
			}
		});
	}

	/**
	 * Replaces the text as one step of undo: the document does it as a removal and an insertion, that the listeners of the undo (the
	 * ones of the dialog) would take as two steps, so they are given just one edit that holds both.
	 */
	private static void replaceAsOneUndoStep(final AbstractDocument document, final MarkdownFormatter.Edit edit)
			throws BadLocationException{
		final UndoableEditListener[] listeners = document.getUndoableEditListeners();
		final CompoundEdit compound = new CompoundEdit();
		final UndoableEditListener collector = e -> compound.addEdit(e.getEdit());
		for(final UndoableEditListener listener : listeners)
			document.removeUndoableEditListener(listener);
		document.addUndoableEditListener(collector);
		try{
			document.replace(edit.from(), edit.to() - edit.from(), edit.replacement(), null);
		}
		finally{
			document.removeUndoableEditListener(collector);
			for(final UndoableEditListener listener : listeners)
				document.addUndoableEditListener(listener);
			compound.end();
			//(also when the replacement failed half way: what was changed can still be undone)
			if(compound.canUndo()){
				final UndoableEditEvent event = new UndoableEditEvent(document, compound);
				for(final UndoableEditListener listener : listeners)
					listener.undoableEditHappened(event);
			}
		}
	}

	/** Makes the change in the document (as the user typing would: the undo and the binding of the field see it) and selects what it says. */
	private void apply(final MarkdownFormatter.Edit edit){
		if(edit == null)
			return;

		try{
			final var document = textArea.getDocument();
			if(document instanceof AbstractDocument abstractDocument)
				replaceAsOneUndoStep(abstractDocument, edit);
			else{
				document.remove(edit.from(), edit.to() - edit.from());
				document.insertString(edit.from(), edit.replacement(), null);
			}
			textArea.select(edit.selectionStart(), edit.selectionEnd());
			textArea.requestFocusInWindow();
		}
		catch(final BadLocationException ignored){
			//the text changed meanwhile: nothing is done
		}
	}

}
