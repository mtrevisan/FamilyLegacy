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
import io.github.mtrevisan.familylegacy.assistant.AssistantCategory;
import io.github.mtrevisan.familylegacy.assistant.AssistantContext;
import io.github.mtrevisan.familylegacy.assistant.AssistantStatistics;
import io.github.mtrevisan.familylegacy.assistant.Diagnostic;
import io.github.mtrevisan.familylegacy.assistant.DiagnosticAction;
import io.github.mtrevisan.familylegacy.assistant.FindingsExport;
import io.github.mtrevisan.familylegacy.assistant.IgnoredFindings;
import io.github.mtrevisan.familylegacy.assistant.Sentences;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.RecordDisplay;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.search.SearchMode;
import io.github.mtrevisan.familylegacy.ui.api.RecordDialog;
import io.github.mtrevisan.familylegacy.ui.components.searches.SearchBox;
import io.github.mtrevisan.familylegacy.ui.dialogs.help.HelpBrowserDialog;
import io.github.mtrevisan.familylegacy.ui.dialogs.help.HelpTopics;
import io.github.mtrevisan.familylegacy.ui.helpers.ComponentOrientations;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import io.github.mtrevisan.familylegacy.ui.helpers.SavedFileNotice;
import io.github.mtrevisan.familylegacy.ui.helpers.ShortcutRegistry;
import io.github.mtrevisan.familylegacy.ui.helpers.SymbolIcon;
import io.github.mtrevisan.familylegacy.ui.helpers.SymbolIcon.Symbol;
import net.miginfocom.swing.MigLayout;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.MenuElement;
import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.text.DefaultEditorKit;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;


/**
 * The palette of the Research Assistant: a search field over two sections, the actions the user can run and the diagnostics
 * about the research. It is driven from the keyboard: type to search (the category names work as filters too), Up and Down to
 * move, Enter to run, Esc to close.
 */
final class ResearchAssistantPalette extends JDialog{

	private static final Logger LOGGER = LoggerFactory.getLogger(ResearchAssistantPalette.class);

	private sealed interface Row permits Header, ActionRow, MenuRow, HelpRow, DiagnosticRow{}

	/**
	 * A heading: the ones of the severities and of the kinds of finding can be collapsed (they have an {@code id}), the other ones are
	 * only a title.
	 */
	private record Header(String title, String id, boolean open) implements Row{

		Header(final String title){
			this(title, null, false);
		}

		boolean isCollapsible(){
			return (id != null);
		}

	}

	private record ActionRow(AssistantAction action) implements Row{}

	/** A command of the menu bar of the window. */
	private record MenuRow(MenuCommands.Entry command) implements Row{}

	/** A page of the help, or a heading of a page. */
	private record HelpRow(HelpTopics.Entry entry) implements Row{}

	private record DiagnosticRow(Diagnostic diagnostic, boolean indented) implements Row{}

	/**
	 * Where the palette was, to open it again in the same place after the user acted on a finding.
	 *
	 * @param query             what was typed
	 * @param showIgnored       whether it showed the ignored findings
	 * @param selectedIdentity  the identity of the selected finding (see {@link ResearchAssistantService#identity(Diagnostic)})
	 * @param selectedIndex     the position of the selected row
	 * @param toggled           the headings the user opened or closed (see {@link #isOpen(String)})
	 */
	record State(String query, Set<SearchMode> modes, boolean showIgnored, String selectedIdentity, int selectedIndex,
			Set<String> toggled,
			boolean selectedOnly, AssistantCategory category){

		/** The state of a palette that was not limited to a category. */
		State(final String query, final Set<SearchMode> modes, final boolean showIgnored, final String selectedIdentity,
				final int selectedIndex, final Set<String> toggled, final boolean selectedOnly){
			this(query, modes, showIgnored, selectedIdentity, selectedIndex, toggled, selectedOnly, null);
		}

	}


	/** The width of the text of the detail, in pixels. */
	private static final int DETAIL_WIDTH = 480;
	/** What the border and the insets of the content take from its width. */
	private static final int DETAIL_MARGIN = 34;
	private static final String ACTION_PREVIOUS = "previous";
	private static final String ACTION_NEXT = "next";
	private static final String ACTION_COLLAPSE = "collapse";
	private static final String ACTION_EXPAND = "expand";
	private static final String ACTION_RUN = "run";
	/** The steps of the bar of the progress: finer than a percent, so that a long provider is seen moving. */
	private static final int PROGRESS_STEPS = 1_000;
	private static final String ACTION_RUN_OTHER = "runOther";
	private static final String ACTION_RUN_THIRD = "runThird";
	private static final String ACTION_RUN_FOURTH = "runFourth";
	private static final String ACTION_IGNORE = "ignore";
	private static final String ACTION_TOGGLE_IGNORED = "toggleIgnored";
	private static final String ACTION_WHERE_USED = "whereUsed";
	private static final String ACTION_EXPORT = "export";
	private static final String ACTION_IGNORE_MORE = "ignoreMore";
	private static final String ACTION_SHOW_IN_VIEW = "showInView";
	private static final String ACTION_NEXT_CATEGORY = "nextCategory";
	/** The ways to put a finding aside for a while: the unit and how many of them. */
	private static final List<Integer> SNOOZE_DAYS = List.of(7, 30, 90, 365);
	/** The start of the address of a link to a record, in the detail. */
	private static final String RECORD_LINK = "record:";
	private static final String ACTION_CLOSE = "close";
	/** How long after the last key the list is made again. */
	private static final int REFRESH_DELAY_MILLIS = 150;
	/** How many commands of the menu bar the palette lists at most. */
	private static final int MAX_MENU_COMMANDS = 30;


	private final ResearchAssistantService service;
	private final AssistantContext context;
	/** The commands of the menu bar of the window the palette was opened from (read once: the palette is short-lived). */
	private final List<MenuCommands.Entry> menuCommands;
	/** The pages of the help and their headings, in the language of the user. */
	private final List<HelpTopics.Entry> helpEntries = HelpTopics.entries(Locale.getDefault());

	//the same modes of the record selection dialog (the button of the options is not in the tab order: the keyboard stays in the search field)
	private final SearchBox searchBox = new SearchBox(0, false);
	private final JTextField searchField = searchBox.field();
	/** Limits the findings to the ones about the record selected in the main window (only there when there is one). */
	private final JCheckBox selectedOnlyCheckBox = new JCheckBox();
	/** Limits the actions and the findings to one category (the first item is "all"). */
	private final JComboBox<Object> categoryComboBox = new JComboBox<>();
	/** What is done with the ignored findings of the file: save them to give them to another file, add the ones of a file. */
	private final JButton exportIgnoredButton = new JButton(I18N.t("assistant.ignored.export"));
	private final JButton importIgnoredButton = new JButton(I18N.t("assistant.ignored.import"));
	private final DefaultListModel<Row> rowsModel = new DefaultListModel<>();
	private final JList<Row> rowsList = new JList<>(rowsModel);
	/** The tallest detail shown so far: the detail never gets shorter, so that the list does not change size while it is scrolled. */
	private int detailHeight;
	/** The text of the detail (without the markup that wraps it), and the width of the label when it was last wrapped. */
	private String detailBody;
	private int detailLabelWidth;
	/** The detail is selectable, to copy it: it is a read-only HTML pane (a label cannot be selected). */
	private final JEditorPane detailLabel = new JEditorPane("text/html", StringUtils.SPACE){
		@Override
		public void setBounds(final int x, final int y, final int width, final int height){
			super.setBounds(x, y, width, height);
			//the width is what it is now: the text wraps again at it
			if(width != detailLabelWidth)
				SwingUtilities.invokeLater(ResearchAssistantPalette.this::applyDetail);
		}

		@Override
		public Dimension getPreferredSize(){
			//the height of the text at the width the pane has (the pane wraps by itself); the width never drives the window
			//never narrower than the palette can be: while the window is laid out the pane is briefly narrow, and the text measured at that
			//width is very tall (and the height, once taken, is never given back)
			final int width = Math.max(getWidth(), DETAIL_WIDTH);
			final Dimension current = getSize();
			setSize(width, Short.MAX_VALUE);
			final Dimension size = super.getPreferredSize();
			setSize(current);
			detailHeight = Math.max(detailHeight, size.height);
			return new Dimension(100, detailHeight);
		}
	};
	private final JLabel statusLabel = new JLabel(StringUtils.SPACE);
	/** Shown while the findings are being computed. */
	private final JProgressBar loadingBar = new JProgressBar();

	/** The findings, once computed away from the event dispatch thread (and {@code null} until then). */
	private volatile List<Diagnostic> diagnostics;
	/** The computation of the findings failed: an empty list is then not "nothing found". */
	private volatile boolean failed;
	/** Set when the palette is closed: what the computation of the findings finds after that is of no use. */
	private volatile boolean disposed;
	private CompletableFuture<?> loading;
	/** Whether the palette shows the findings the user ignored, instead of the ones to look at. */
	private boolean showIgnored;
	/** The headings the user opened: everything starts collapsed (the headings opened by the user). */
	private final Set<String> toggled = new HashSet<>();
	/** The headings the user closed while searching (everything is open then, until the user closes a heading). */
	private final Set<String> closedWhileSearching = new HashSet<>();
	/** Lists again a moment after the last key (see {@link #refreshSoon()}). */
	private final Timer refreshTimer = new Timer(REFRESH_DELAY_MILLIS, e -> refresh());
	/** What happened to the findings since the user acted on one (kept until the palette is closed), or empty. */
	private String notice = "";
	/** Whether the constructor is done (the state can be read). */
	private final boolean initialized;
	/** The state of the last palette, to restore the selection once the findings are computed (or {@code null}). */
	private State restoreOnLoad;


	ResearchAssistantPalette(final ResearchAssistantService service, final AssistantContext context){
		this(service, context, null, null);
	}

	/**
	 * The palette opened again after the user acted on a finding: the findings are the ones just computed, and the search, the view
	 * and the selection are the ones the user left.
	 *
	 * @param recalculation the findings computed again, with how many are resolved and how many are new ({@code null} if the palette
	 *                      is opened for the first time)
	 * @param state         where the palette was ({@code null} if the palette is opened for the first time)
	 */
	ResearchAssistantPalette(final ResearchAssistantService service, final AssistantContext context,
			final ResearchAssistantService.Recalculation recalculation, final State state){
		super(SwingAssistantContext.owner(context), I18N.t("assistant.title"), ModalityType.MODELESS);

		setDefaultCloseOperation(DISPOSE_ON_CLOSE);
		//clicking outside the palette closes it (as for a popup): the window loses the focus
		addWindowFocusListener(new WindowAdapter(){
			@Override
			public void windowLostFocus(final WindowEvent e){
				if(e.getOppositeWindow() != null && e.getOppositeWindow().getOwner() == ResearchAssistantPalette.this)
					return;

				service.paletteClosedByFocusLoss();
				dispose();
			}
		});

		this.service = service;
		this.context = context;
		this.menuCommands = MenuCommands.of(context);

		initComponents();
		if(recalculation != null){
			diagnostics = recalculation.findings();
			notice = I18N.tf("assistant.recalculated", recalculation.resolved(), recalculation.added());
			showIgnored = state.showIgnored();
			//what the user had opened stays so, and the group of the finding they acted on is open, to show it
			toggled.addAll(state.toggled());
			for(final Diagnostic d : diagnostics)
				if(ResearchAssistantService.identity(d).equals(state.selectedIdentity())){
					toggled.add(severityId(d.severity()));
					toggled.add(kindId(d));
				}
			searchField.setText(state.query());
			searchBox.setSelected(SearchMode.WHOLE_WORD, state.modes().contains(SearchMode.WHOLE_WORD));
			searchBox.setSelected(SearchMode.FUZZY, state.modes().contains(SearchMode.FUZZY));
			selectedOnlyCheckBox.setSelected(state.selectedOnly());
			categoryComboBox.setSelectedItem(state.category() != null? state.category(): categoryComboBox.getItemAt(0));
			refresh();
			selectFinding(state);
		}
		else{
			//opened again after being closed: the tree is as the user left it (the selection is restored when the findings arrive)
			final State last = service.lastState();
			if(last != null){
				toggled.addAll(last.toggled());
				showIgnored = last.showIgnored();
				searchField.setText(last.query());
				searchBox.setSelected(SearchMode.WHOLE_WORD, last.modes().contains(SearchMode.WHOLE_WORD));
				searchBox.setSelected(SearchMode.FUZZY, last.modes().contains(SearchMode.FUZZY));
				selectedOnlyCheckBox.setSelected(last.selectedOnly());
				categoryComboBox.setSelectedItem(last.category() != null? last.category(): categoryComboBox.getItemAt(0));
				restoreOnLoad = last;
			}
			refresh();
			loadDiagnostics();
		}
		initialized = true;

		pack();
		setLocationRelativeTo(SwingAssistantContext.owner(context));
	}


	@Override
	public void dispose(){
		if(initialized)
			service.rememberState(currentState());
		disposed = true;
		refreshTimer.stop();
		if(loading != null)
			loading.cancel(true);
		super.dispose();
	}

	private void initComponents(){
		setUndecorated(true);

		searchBox.setHint(I18N.t("assistant.search.placeholder"));
		searchBox.onOptionChange(this::refresh);
		refreshTimer.setRepeats(false);
		searchField.getDocument().addDocumentListener(new DocumentListener(){
			@Override
			public void insertUpdate(final DocumentEvent e){
				queryChanged();
			}

			@Override
			public void removeUpdate(final DocumentEvent e){
				queryChanged();
			}

			@Override
			public void changedUpdate(final DocumentEvent e){
				queryChanged();
			}
		});
		bindKeys();
		//ESC closes the palette wherever the focus is in it, not only in the search field
		getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
			JComponent.WHEN_IN_FOCUSED_WINDOW);

		rowsList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		rowsList.setFocusable(false);
		rowsList.setVisibleRowCount(12);
		//the list always has the same height, whatever it holds (the detail is what makes the window taller)
		rowsList.setFixedCellHeight(getFontMetrics(rowsList.getFont()).getHeight() + 8);
		detailLabel.setEditable(false);
		//the records of a finding are links that open them
		detailLabel.addHyperlinkListener(event -> {
			//the hand over a link
			if(event.getEventType() == javax.swing.event.HyperlinkEvent.EventType.ENTERED)
				detailLabel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			else if(event.getEventType() == javax.swing.event.HyperlinkEvent.EventType.EXITED)
				detailLabel.setCursor(Cursor.getDefaultCursor());
			if(event.getEventType() == javax.swing.event.HyperlinkEvent.EventType.ACTIVATED && event.getDescription() != null
					&& event.getDescription().startsWith(RECORD_LINK))
				openRecord(event.getDescription().substring(RECORD_LINK.length()));
		});
		detailLabel.setOpaque(false);
		detailLabel.setBorder(null);
		detailLabel.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
		detailLabel.setFont(UIManager.getFont("Label.font"));
		detailLabel.setForeground(UIManager.getColor("Label.foreground"));
		//the text wraps, so the detail does not hold the window wide
		detailLabel.setMinimumSize(new Dimension(100, 0));
		rowsList.setCellRenderer((list, value, index, selected, focus) -> render(list, value, selected));
		rowsList.addListSelectionListener(e -> showDetail());
		rowsList.addMouseListener(new MouseAdapter(){
			@Override
			public void mouseClicked(final MouseEvent e){
				//a double click runs what is under it, or opens or closes a heading (a single click only selects it)
				if(e.getClickCount() == 2 && !SwingUtilities.isRightMouseButton(e))
					runSelected(0);
			}

			@Override
			public void mousePressed(final MouseEvent e){
				showPopupOf(e);
			}

			@Override
			public void mouseReleased(final MouseEvent e){
				showPopupOf(e);
			}

			/** The menu of the ways to ignore a finding opens on the right click, on the row that was clicked. */
			private void showPopupOf(final MouseEvent e){
				if(!e.isPopupTrigger())
					return;

				final int index = rowsList.locationToIndex(e.getPoint());
				if(index < 0 || !rowsList.getCellBounds(index, index).contains(e.getPoint()))
					return;

				rowsList.setSelectedIndex(index);
				showIgnoreMenu(e.getPoint());
			}
		});

		final JPanel content = new JPanel(new MigLayout("fill,wrap 1,ins 8", "[grow,fill,500::]", "[]3[]5[grow,fill]5[]5[]15[]"));
		content.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(UIManager.getColor("Component.borderColor")),
			BorderFactory.createEmptyBorder(4, 4, 4, 4)));
		content.add(searchBox);
		final JPanel modes = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
		modes.setOpaque(false);
		final String selectedId = context.selectedRecord()
			.map(FLEFRecord::getId)
			.orElse(null);
		if(selectedId != null){
			selectedOnlyCheckBox.setText(I18N.tf("assistant.selected_only", RecordDisplay.describe(context.selectedRecord().orElseThrow(),
				context.model())));
			selectedOnlyCheckBox.setFocusable(false);
			//opened from an editor, only the findings about its record (the user can ask for all of them)
			selectedOnlyCheckBox.setSelected(SwingAssistantContext.of(context).window() instanceof RecordDialog);
			selectedOnlyCheckBox.addActionListener(e -> refresh());
			modes.add(selectedOnlyCheckBox);
		}
		//the category limits the actions and the findings (typing its name does too, but the list of the categories shows what there is)
		categoryComboBox.addItem(I18N.t("assistant.category.all"));
		for(final AssistantCategory category : AssistantCategory.values())
			categoryComboBox.addItem(category);
		categoryComboBox.setRenderer(new DefaultListCellRenderer(){
			@Override
			public Component getListCellRendererComponent(final JList<?> list, final Object value, final int index,
					final boolean selected, final boolean focus){
				return super.getListCellRendererComponent(list, (value instanceof AssistantCategory category? category.title(): value), index,
					selected, focus);
			}
		});
		categoryComboBox.setFocusable(false);
		categoryComboBox.setToolTipText(I18N.tf("assistant.category.filter", shortcut("L")));
		categoryComboBox.addActionListener(e -> refresh());
		modes.add(categoryComboBox);
		//what can be done with the ignored findings, only while they are shown
		for(final JButton button : List.of(exportIgnoredButton, importIgnoredButton)){
			button.setFocusable(false);
			button.setVisible(false);
			modes.add(button);
		}
		exportIgnoredButton.addActionListener(e -> exportIgnored());
		importIgnoredButton.addActionListener(e -> importIgnored());
		content.add(modes);
		content.add(new JScrollPane(rowsList));
		content.add(detailLabel);
		content.add(statusLabel);
		//the bar says how far the computation is, and the status line the percentage: the findings appear when it is full
		loadingBar.setMaximum(PROGRESS_STEPS);
		loadingBar.setIndeterminate(true);
		content.add(loadingBar, "h 8!");
		//the children would inherit the resize cursor left on the content panel when the mouse leaves its border for them
		for(final Component child : content.getComponents())
			child.setCursor(Cursor.getDefaultCursor());
		setContentPane(content);
		//the palette has no title bar: it is moved by dragging it from anywhere that is not the list or the search field
		for(final JComponent draggable : List.of(content, modes, statusLabel, loadingBar))
			makeDraggable(draggable);
	}

	/**
	 * Lets the window be moved by dragging a component, and resized by dragging its border (the {@code content} panel is the border,
	 * the other components only move the window).
	 */
	private void makeDraggable(final JComponent component){
		final boolean border = (component == getContentPane());
		final MouseAdapter drag = new MouseAdapter(){
			private Point pressedAt;
			private int edges;

			private int edgesAt(final MouseEvent e){
				if(!border)
					return 0;

				final int margin = 8;
				final Point p = e.getPoint();
				final int w = component.getWidth();
				final int h = component.getHeight();
				return (p.x < margin? 1: 0) | (p.x >= w - margin? 2: 0) | (p.y < margin? 4: 0) | (p.y >= h - margin? 8: 0);
			}

			@Override
			public void mouseMoved(final MouseEvent e){
				final int at = edgesAt(e);
				component.setCursor(Cursor.getPredefinedCursor(switch(at){
					case 1 -> Cursor.W_RESIZE_CURSOR;
					case 2 -> Cursor.E_RESIZE_CURSOR;
					case 4 -> Cursor.N_RESIZE_CURSOR;
					case 8 -> Cursor.S_RESIZE_CURSOR;
					case 5 -> Cursor.NW_RESIZE_CURSOR;
					case 6 -> Cursor.NE_RESIZE_CURSOR;
					case 9 -> Cursor.SW_RESIZE_CURSOR;
					case 10 -> Cursor.SE_RESIZE_CURSOR;
					default -> Cursor.DEFAULT_CURSOR;
				}));
			}

			@Override
			public void mousePressed(final MouseEvent e){
				pressedAt = e.getLocationOnScreen();
				edges = edgesAt(e);
			}

			@Override
			public void mouseDragged(final MouseEvent e){
				if(pressedAt == null)
					return;

				final Point now = e.getLocationOnScreen();
				final int dx = now.x - pressedAt.x;
				final int dy = now.y - pressedAt.y;
				if(edges == 0)
					setLocation(getX() + dx, getY() + dy);
				else{
					final Dimension min = getMinimumSize();
					int x = getX();
					int y = getY();
					int width = getWidth();
					int height = getHeight();
					if((edges & 1) != 0){
						final int newWidth = Math.max(min.width, width - dx);
						x += width - newWidth;
						width = newWidth;
					}
					if((edges & 2) != 0)
						width = Math.max(min.width, width + dx);
					if((edges & 4) != 0){
						final int newHeight = Math.max(min.height, height - dy);
						y += height - newHeight;
						height = newHeight;
					}
					if((edges & 8) != 0)
						height = Math.max(min.height, height + dy);
					setBounds(x, y, width, height);
					validate();
				}
				pressedAt = now;
			}
		};
		component.addMouseListener(drag);
		component.addMouseMotionListener(drag);
	}

	private void bindKeys(){
		final var inputMap = searchField.getInputMap(JTextField.WHEN_FOCUSED);
		final var actionMap = searchField.getActionMap();
		inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0), ACTION_PREVIOUS);
		inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), ACTION_NEXT);
		inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), ACTION_RUN);
		inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()), ACTION_RUN_OTHER);
		inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER,
			Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx() | InputEvent.SHIFT_DOWN_MASK), ACTION_RUN_THIRD);
		inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER,
			Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx() | InputEvent.ALT_DOWN_MASK), ACTION_RUN_FOURTH);
		inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_D, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()), ACTION_IGNORE);
		inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_I, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()),
			ACTION_TOGGLE_IGNORED);
		inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_U, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()), ACTION_WHERE_USED);
		inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_E, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()), ACTION_EXPORT);
		inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_D,
			Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx() | InputEvent.SHIFT_DOWN_MASK), ACTION_IGNORE_MORE);
		inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_G, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()), ACTION_SHOW_IN_VIEW);
		inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_L, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()), ACTION_NEXT_CATEGORY);
		inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), ACTION_CLOSE);
		actionMap.put(ACTION_IGNORE_MORE, new SimpleAction(() -> showIgnoreMenu(null)));
		actionMap.put(ACTION_SHOW_IN_VIEW, new SimpleAction(this::showInView));
		actionMap.put(ACTION_NEXT_CATEGORY, new SimpleAction(this::nextCategory));
		actionMap.put(ACTION_IGNORE, new SimpleAction(this::toggleIgnoreSelected));
		actionMap.put(ACTION_TOGGLE_IGNORED, new SimpleAction(this::toggleIgnoredView));
		actionMap.put(ACTION_WHERE_USED, new SimpleAction(this::showWhereUsed));
		actionMap.put(ACTION_EXPORT, new SimpleAction(this::exportFindings));
		actionMap.put(ACTION_PREVIOUS, new SimpleAction(() -> move(-1)));
		actionMap.put(ACTION_NEXT, new SimpleAction(() -> move(1)));
		actionMap.put(ACTION_RUN, new SimpleAction(() -> runSelected(0)));
		actionMap.put(ACTION_RUN_OTHER, new SimpleAction(() -> runSelected(1)));
		actionMap.put(ACTION_RUN_THIRD, new SimpleAction(() -> runSelected(2)));
		actionMap.put(ACTION_RUN_FOURTH, new SimpleAction(() -> runSelected(3)));
		actionMap.put(ACTION_CLOSE, new SimpleAction(this::dispose));

		//as in a tree: Right opens a heading (or goes to its first child), Left closes it (or goes to its parent); while something is
		//typed the arrows keep moving the caret (and everything is open anyway)
		inputMap.put(KeyStroke.getKeyStroke(ComponentOrientations.keyTowardsStart(), 0), ACTION_COLLAPSE);
		inputMap.put(KeyStroke.getKeyStroke(ComponentOrientations.keyTowardsEnd(), 0), ACTION_EXPAND);
		actionMap.put(ACTION_COLLAPSE, new AbstractAction(){
			@Override
			public void actionPerformed(final ActionEvent e){
				if(!searchField.getText().isEmpty())
					caretAction(DefaultEditorKit.backwardAction, e);
				else
					collapseSelected();
			}
		});
		actionMap.put(ACTION_EXPAND, new AbstractAction(){
			@Override
			public void actionPerformed(final ActionEvent e){
				if(!searchField.getText().isEmpty())
					caretAction(DefaultEditorKit.forwardAction, e);
				else
					expandSelected();
			}
		});
	}

	/** Runs the caret movement of the text field that the arrow replaced in the key map. */
	private void caretAction(final String name, final ActionEvent e){
		final Action action = searchField.getActionMap().get(name);
		if(action != null)
			action.actionPerformed(new ActionEvent(searchField, e.getID(), e.getActionCommand(), e.getWhen(), e.getModifiers()));
	}

	/** The level of a row in the list: a severity is at the top, a kind under it, a finding under a kind (or a severity). */
	private static int level(final Row row){
		return switch(row){
			case Header h when h.isCollapsible() -> (h.id().startsWith("s:")? 0: 1);
			case DiagnosticRow d -> (d.indented()? 2: 1);
			default -> 0;
		};
	}

	/** Left, as in a tree: closes an open heading, otherwise selects the parent. */
	void collapseSelected(){
		final int index = rowsList.getSelectedIndex();
		if(index < 0)
			return;

		final Row row = rowsModel.get(index);
		if(row instanceof Header header && header.isCollapsible() && header.open()){
			toggleSelected();
			return;
		}
		if(row instanceof Header header && !header.isCollapsible() || row instanceof ActionRow)
			return;

		final int level = level(row);
		for(int i = index - 1; i >= 0; i --)
			if(rowsModel.get(i) instanceof Header h && h.isCollapsible() && level(h) < level){
				rowsList.setSelectedIndex(i);
				rowsList.ensureIndexIsVisible(i);
				return;
			}
	}

	/** Right, as in a tree: opens a closed heading, otherwise selects its first child. */
	void expandSelected(){
		if(!(rowsList.getSelectedValue() instanceof Header header) || !header.isCollapsible())
			return;

		if(!header.open()){
			toggleSelected();
			return;
		}
		final int next = rowsList.getSelectedIndex() + 1;
		if(next < rowsModel.size() && level(rowsModel.get(next)) > level(header)){
			rowsList.setSelectedIndex(next);
			rowsList.ensureIndexIsVisible(next);
		}
	}

	private static final class SimpleAction extends javax.swing.AbstractAction{

		private final Runnable runnable;

		SimpleAction(final Runnable runnable){
			this.runnable = runnable;
		}

		@Override
		public void actionPerformed(final ActionEvent e){
			runnable.run();
		}

	}


	/** Computes the findings away from the event dispatch thread: a provider can inspect the whole model. */
	private void loadDiagnostics(){
		//a copy of the model, taken here on the event dispatch thread: the actions keep the context with the model itself
		final AssistantContext reading = context.forReading();
		loading = CompletableFuture
			.supplyAsync(() -> FindingLevels.visible(service.diagnose(reading, this::showProgress)))
			.exceptionally(e -> {
				LOGGER.warn("Cannot compute the findings: {}", e.toString());
				failed = true;
				return List.of();
			})
			.thenAccept(found -> SwingUtilities.invokeLater(() -> {
				//closed meanwhile: the findings are not shown, and not counted as shown
				if(disposed)
					return;

				diagnostics = found;
				countShown(found);
				refresh();
				if(restoreOnLoad != null){
					selectFinding(restoreOnLoad);
					restoreOnLoad = null;
				}
			}));
	}

	/** Counts the findings that the palette lists (the ones to look at, by kind): what the user does is compared with them. */
	private void countShown(final List<Diagnostic> found){
		final AssistantStatistics statistics = service.statistics();
		if(!statistics.isEnabled())
			return;

		final Map<String, Long> byKind = new LinkedHashMap<>();
		for(final Diagnostic d : service.ignoredFindings().split(context.scope(), found).active())
			byKind.merge(d.kind(), 1L, Long::sum);
		byKind.forEach((kind, amount) -> statistics.add(kind, AssistantStatistics.Event.SHOWN, amount, -1));
	}

	/** Counts what the user did with a finding (only its kind and where it was in the list: nothing about the research). */
	private void count(final Diagnostic finding, final AssistantStatistics.Event event){
		final AssistantStatistics statistics = service.statistics();
		if(!statistics.isEnabled())
			return;

		int position = -1;
		int seen = 0;
		for(int i = 0; i < rowsModel.size(); i ++)
			if(rowsModel.get(i) instanceof DiagnosticRow row){
				if(row.diagnostic() == finding){
					position = seen;
					break;
				}
				seen ++;
			}
		statistics.record(finding.kind(), event, position);
	}

	/** Shows how far the computation is (it is told from the thread that computes, so it hands over to the event dispatch thread). */
	private void showProgress(final double fraction){
		final int step = (int)Math.round(Math.clamp(fraction, 0., 1.) * PROGRESS_STEPS);
		SwingUtilities.invokeLater(() -> {
			//the findings may have arrived while this was waiting, or the palette was closed
			if(diagnostics != null || disposed)
				return;

			loadingBar.setIndeterminate(false);
			//never back: the updates are handed over in order, but one that is late must not move the bar back
			if(step > loadingBar.getValue())
				loadingBar.setValue(step);
			statusLabel.setText(I18N.tf("assistant.loading.progress", loadingBar.getValue() / (PROGRESS_STEPS / 100)));
		});
	}

	private Set<SearchMode> searchModes(){
		return searchBox.modes();
	}

	/**
	 * Lists again after the user stopped typing for a moment: matching all the findings is not done for each key (typing fast, or
	 * deleting, would make the palette lag).
	 */
	private void queryChanged(){
		//a new search opens everything again
		if(searchField.getText().isBlank())
			closedWhileSearching.clear();
		refreshSoon();
	}

	private void refreshSoon(){
		if(disposed)
			return;

		refreshTimer.restart();
	}

	/** Shows what was typed if the list is not up to date yet (before the list is used: moved in, or a row is run). */
	private void catchUp(){
		if(refreshTimer.isRunning())
			refresh();
	}

	private void refresh(){
		final String query = searchField.getText();
		//what was typed is shown now: a refresh that was waiting is not needed
		refreshTimer.stop();
		//the rows are built apart and put in the list at once: one change for the list, not one for each row
		final List<Row> rows = new ArrayList<>();

		//the commands are not about findings: they are not listed with the ignored ones
		final AssistantCategory category = selectedCategory();
		final List<ResearchAssistantService.RankedAction> actions = (showIgnored? List.of(): service.search(query, searchModes(), context).stream()
			.filter(a -> category == null || a.action().category() == category)
			.toList());
		if(!actions.isEmpty()){
			rows.add(new Header(I18N.t("assistant.section.actions")));
			actions.forEach(a -> rows.add(new ActionRow(a.action())));
		}
		//the commands of the menu bar: only while something is typed (they are too many to list), and, as for the actions, not when
		//the ignored findings are shown or a category is chosen (a command has none)
		final List<MenuCommands.Entry> commands = (showIgnored || category != null? List.of()
			: ResearchAssistantService.searchMenu(query, searchModes(), menuCommands).stream()
				.limit(MAX_MENU_COMMANDS)
				.toList());
		if(!commands.isEmpty()){
			rows.add(new Header(I18N.t("assistant.section.menu")));
			commands.forEach(c -> rows.add(new MenuRow(c)));
		}
		//the same for the pages of the help
		final List<HelpTopics.Entry> pages = (showIgnored || category != null? List.of()
			: ResearchAssistantService.searchHelp(query, searchModes(), helpEntries).stream()
				.limit(MAX_MENU_COMMANDS)
				.toList());
		if(!pages.isEmpty()){
			rows.add(new Header(I18N.t("assistant.section.help")));
			pages.forEach(p -> rows.add(new HelpRow(p)));
		}
		final List<Diagnostic> found = diagnostics;
		final IgnoredFindings.Split split = (found != null
			? service.ignoredFindings().split(context.scope(), found)
			: new IgnoredFindings.Split(List.of(), List.of()));
		//most severe first (the sort is stable): within the same severity the ones about the selected record come first
		final List<Diagnostic> matching = aboutSelected(ResearchAssistantService.filter(query, searchModes(),
				(showIgnored? split.ignored(): split.active()))).stream()
			.filter(d -> category == null || d.category() == category)
			.sorted(Comparator.comparing(Diagnostic::severity))
			.toList();
		if(!matching.isEmpty())
			if(showIgnored){
				rows.add(new Header(I18N.t("assistant.section.ignored")));
				matching.forEach(d -> rows.add(new DiagnosticRow(d, false)));
			}
			else
				//errors, then warnings, then information, each with its own heading
				for(final Diagnostic.Severity severity : Diagnostic.Severity.values()){
					final List<Diagnostic> ofSeverity = matching.stream()
						.filter(d -> d.severity() == severity)
						.toList();
					if(ofSeverity.isEmpty())
						continue;

					final String severityId = severityId(severity);
					final boolean severityOpen = isOpen(severityId);
					rows.add(new Header(I18N.tf(switch(severity){
						case ERROR -> "assistant.section.errors";
						case WARNING -> "assistant.section.warnings";
						case INFORMATION -> "assistant.section.information";
					}, ofSeverity.size()), severityId, severityOpen));
					if(!severityOpen)
						continue;

					//and in each, the findings of the same kind under their own heading (the kinds in the order of the findings, so that
					//the ones about the selected record come first)
					final Map<String, List<Diagnostic>> ofKind = new LinkedHashMap<>();
					for(final Diagnostic d : ofSeverity)
						ofKind.computeIfAbsent(d.kind(), k -> new ArrayList<>())
							.add(d);
					for(final List<Diagnostic> group : ofKind.values()){
						final String kindId = kindId(group.getFirst());
						final boolean kindOpen = isOpen(kindId);
						rows.add(new Header(I18N.tf("assistant.group.count", kindLabel(group.getFirst()), group.size()), kindId, kindOpen));
						if(kindOpen)
							group.forEach(d -> rows.add(new DiagnosticRow(d, true)));
					}
				}
		rowsModel.clear();
		rowsModel.addAll(rows);

		final String ignoredStatus = (showIgnored
			? I18N.tf("assistant.ignored.showing", shortcut("I"))
			: (split.ignored().isEmpty()? "": I18N.tf("assistant.ignored.count", split.ignored().size(), shortcut("I"))));
		final String exportStatus = (found == null || found.isEmpty()? "": I18N.tf("assistant.export.hint", shortcut("E")));
		final String status = Sentences.status(Stream.of(notice, ignoredStatus, exportStatus)
			.filter(part -> !part.isEmpty())
			.toList());
		final boolean loading = (found == null);
		loadingBar.setVisible(loading);
		exportIgnoredButton.setVisible(showIgnored);
		importIgnoredButton.setVisible(showIgnored);
		exportIgnoredButton.setEnabled(service.ignoredFindings().count(context.scope()) > 0);
		statusLabel.setText(loading? I18N.t("assistant.loading"): (status.isEmpty()? StringUtils.SPACE: status));
		if(loading && rowsModel.isEmpty())
			detailLabel.setText(null);
		else if(rowsModel.isEmpty())
			detailLabel.setText(I18N.t(failed? "assistant.failed": (showIgnored? "assistant.ignored.none": "assistant.no_results")));
		else
			move(0);
	}

	/**
	 * The findings about the record selected in the main window come first (the order is otherwise kept), or are the only ones if the
	 * user asked for that. Without a selection nothing changes.
	 */
	private List<Diagnostic> aboutSelected(final List<Diagnostic> findings){
		final String selectedId = context.selectedRecordId();
		if(selectedId == null || context.selectedRecord().isEmpty())
			return findings;

		return ResearchAssistantService.aboutRecord(findings, selectedId, selectedOnlyCheckBox.isSelected());
	}

	/**
	 * @return the name of the kind of a finding, for the heading of its group: the one the messages give to the kind
	 * ({@code assistant.kind.<kind>}), or the words of the kind after its category
	 */
	static String kindLabel(final Diagnostic diagnostic){
		final String kind = diagnostic.kind();
		final int dot = kind.indexOf('.');
		final String words = (dot >= 0? kind.substring(dot + 1): kind).replace('.', ' ').replace('_', ' ');
		return I18N.t("assistant.kind." + kind, diagnostic.category().title() + ": " + words);
	}

	/** Shows the findings the user ignored, or the ones to look at. */
	private void toggleIgnoredView(){
		showIgnored = !showIgnored;
		refresh();
	}

	/**
	 * Ignores the selected finding, or shows it again if it is one of the ignored. The choice is kept next to the file, in its {@code .meta} folder
	 * (never in the records), and the finding comes back by itself if the data it reports changes.
	 */
	private void toggleIgnoreSelected(){
		if(!(rowsList.getSelectedValue() instanceof DiagnosticRow row) || !row.diagnostic().isIgnorable())
			return;

		final int index = rowsList.getSelectedIndex();
		count(row.diagnostic(), showIgnored? AssistantStatistics.Event.RESTORED: AssistantStatistics.Event.IGNORED);
		if(showIgnored)
			service.ignoredFindings().restore(context.scope(), row.diagnostic());
		else
			service.ignoredFindings().ignore(context.scope(), row.diagnostic());
		refresh();
		selectNear(index);
	}

	/** @return the category the actions and the findings are limited to, or {@code null} for all of them */
	private AssistantCategory selectedCategory(){
		return (categoryComboBox.getSelectedItem() instanceof AssistantCategory category? category: null);
	}

	/** Limits to the next category (after the last one, to all of them). */
	private void nextCategory(){
		final int next = (categoryComboBox.getSelectedIndex() + 1) % categoryComboBox.getItemCount();
		categoryComboBox.setSelectedIndex(next);
	}

	/**
	 * Does something to the ignored findings of the file for the selected finding, then lists them again with the selection where it was.
	 */
	private void changeIgnored(final Runnable change){
		final int index = rowsList.getSelectedIndex();
		change.run();
		refresh();
		selectNear(index);
	}

	/**
	 * The other ways to ignore the selected finding, in a menu next to it (Ctrl+Shift+D, or the right click): all the findings of its
	 * kind, all the ones about its first record, putting it aside for a while. Among the ignored findings it shows it again.
	 *
	 * @param at where the menu opens, in the coordinates of the list ({@code null}: under the selected row)
	 */
	private void showIgnoreMenu(final Point at){
		if(!(rowsList.getSelectedValue() instanceof DiagnosticRow row) || !row.diagnostic().isIgnorable())
			return;

		final Diagnostic finding = row.diagnostic();
		final String scope = context.scope();
		final IgnoredFindings ignored = service.ignoredFindings();
		final JPopupMenu menu = new JPopupMenu();
		if(showIgnored){
			final boolean byRule = ignored.isIgnoredByRule(scope, finding);
			menu.add(menuItem((byRule? I18N.t("assistant.restore.with_rule"): I18N.t("assistant.restore")),
				() -> changeIgnored(() -> {
					count(finding, AssistantStatistics.Event.RESTORED);
					ignored.restore(scope, finding);
				})));
		}
		else{
			menu.add(menuItem(I18N.t("assistant.ignore"), () -> changeIgnored(() -> {
				count(finding, AssistantStatistics.Event.IGNORED);
				ignored.ignore(scope, finding);
			})));
			menu.add(menuItem(I18N.tf("assistant.ignore.kind", kindLabel(finding)), () -> changeIgnored(() -> {
				count(finding, AssistantStatistics.Event.IGNORED_KIND);
				ignored.ignoreKind(scope, finding);
			})));
			if(!finding.recordIds().isEmpty() && context.model() != null){
				final String recordId = finding.recordIds().getFirst();
				final FLEFRecord record = context.model().getRecordById(recordId);
				final String name = (record != null? RecordDisplay.describe(record, context.model()): recordId);
				menu.add(menuItem(I18N.tf("assistant.ignore.record", name), () -> changeIgnored(() -> {
					count(finding, AssistantStatistics.Event.IGNORED_RECORD);
					ignored.ignoreRecord(scope, recordId);
				})));
			}
			menu.addSeparator();
			for(final int days : SNOOZE_DAYS)
				menu.add(menuItem(I18N.tf("assistant.snooze", snoozeLabel(days)),
					() -> changeIgnored(() -> {
						count(finding, AssistantStatistics.Event.SNOOZED);
						ignored.snooze(scope, finding, LocalDate.now().plusDays(days));
					})));
		}

		final int index = rowsList.getSelectedIndex();
		final Rectangle cell = rowsList.getCellBounds(index, index);
		final Point where = (at != null? at: new Point(cell != null? cell.x + 24: 0, cell != null? cell.y + cell.height: 0));
		menu.show(rowsList, where.x, where.y);
		//from the keyboard: the arrows move in the menu, Enter chooses
		if(menu.getComponentCount() > 0 && menu.getComponent(0) instanceof JMenuItem first)
			MenuSelectionManager.defaultManager().setSelectedPath(new MenuElement[]{menu, first});
	}

	private static JMenuItem menuItem(final String text, final Runnable action){
		final JMenuItem item = new JMenuItem(text);
		item.addActionListener(e -> action.run());
		return item;
	}

	private static String snoozeLabel(final int days){
		return switch(days){
			case 7 -> I18N.t("assistant.snooze.week");
			case 30 -> I18N.t("assistant.snooze.month");
			case 90 -> I18N.t("assistant.snooze.quarter");
			default -> I18N.t("assistant.snooze.year");
		};
	}

	/**
	 * Shows the record of the selected finding in the main window (the individual it is about, selected in its view). The palette closes
	 * first, as for the actions of a finding. Nothing changes in the research.
	 */
	private void showInView(){
		if(!(rowsList.getSelectedValue() instanceof DiagnosticRow row))
			return;

		final String id = service.viewableRecord(context.model(), row.diagnostic().recordIds());
		if(id == null)
			return;

		count(row.diagnostic(), AssistantStatistics.Event.VIEWED);
		dispose();
		SwingUtilities.invokeLater(() -> service.showRecord(id));
	}

	/** Saves what is ignored in the file in a small text file, to give it to the same file once it is renamed or moved, or on another machine. */
	private void exportIgnored(){
		final JFileChooser chooser = new JFileChooser();
		chooser.setDialogTitle(I18N.t("assistant.ignored.export"));
		chooser.setSelectedFile(new File("assistant-ignored.txt"));
		if(chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION)
			return;

		final File file = chooser.getSelectedFile();
		if(file.exists() && MessageDialogs.confirm(this, I18N.tf("assistant.export.overwrite", file.getName()),
				I18N.t("assistant.ignored.export"), JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION)
			return;

		try{
			Files.writeString(file.toPath(), service.ignoredFindings().export(context.scope()), StandardCharsets.UTF_8);
			SavedFileNotice.show(this, I18N.t("assistant.ignored.export"), I18N.tf("assistant.ignored.exported",
				service.ignoredFindings().count(context.scope()), file.getName()), file);
		}
		catch(final IOException ioe){
			LOGGER.warn("Cannot export the ignored findings: {}", ioe.toString());
			MessageDialogs.show(this, I18N.t("assistant.export.error") + "\n" + ioe.getMessage(), I18N.t("assistant.ignored.export"),
				JOptionPane.ERROR_MESSAGE);
		}
	}

	/** Adds to what is ignored in the file what a file written by {@link #exportIgnored()} holds. */
	private void importIgnored(){
		final JFileChooser chooser = new JFileChooser();
		chooser.setDialogTitle(I18N.t("assistant.ignored.import"));
		if(chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION)
			return;

		try{
			final int added = service.ignoredFindings().importFrom(context.scope(),
				Files.readString(chooser.getSelectedFile().toPath(), StandardCharsets.UTF_8));
			refresh();
			MessageDialogs.show(this, I18N.tf("assistant.ignored.imported", added), I18N.t("assistant.ignored.import"),
				JOptionPane.INFORMATION_MESSAGE);
		}
		catch(final IOException | IllegalArgumentException e){
			LOGGER.warn("Cannot import the ignored findings: {}", e.toString());
			MessageDialogs.show(this, I18N.t("assistant.ignored.import.error"), I18N.t("assistant.ignored.import"),
				JOptionPane.ERROR_MESSAGE);
		}
	}

	/**
	 * Selects the finding the user had selected when they acted on it, if it is still there; otherwise the one that took its place (the
	 * next one, or the last if it was the last).
	 */
	private void selectFinding(final State state){
		for(int i = 0; i < rowsModel.size(); i ++)
			if(rowsModel.get(i) instanceof DiagnosticRow row
					&& ResearchAssistantService.identity(row.diagnostic()).equals(state.selectedIdentity())){
				rowsList.setSelectedIndex(i);
				rowsList.ensureIndexIsVisible(i);
				return;
			}

		selectNear(state.selectedIndex());
	}

	/** Selects the row at an index, or the nearest one that is not a title (the one before if there is none after). */
	private void selectNear(final int index){
		final int size = rowsModel.size();
		for(int candidate = Math.min(index, size - 1); candidate >= 0; candidate --)
			if(!(rowsModel.get(candidate) instanceof Header header && !header.isCollapsible())){
				rowsList.setSelectedIndex(candidate);
				rowsList.ensureIndexIsVisible(candidate);
				return;
			}
	}

	/**
	 * Moves the selection by a row, skipping the titles (the headings that can be collapsed are rows of their own).
	 *
	 * @param delta {@code -1} for the previous row, {@code 1} for the next one, {@code 0} to select the first one
	 */
	private void move(final int delta){
		catchUp();
		final int size = rowsModel.size();
		final int step = (delta < 0? -1: 1);
		int index = rowsList.getSelectedIndex();
		if(delta == 0 || index < 0)
			index = (step < 0? size: -1);
		do{
			index += step;
		}while(index >= 0 && index < size && rowsModel.get(index) instanceof Header header && !header.isCollapsible());

		if(index >= 0 && index < size){
			rowsList.setSelectedIndex(index);
			rowsList.ensureIndexIsVisible(index);
		}
	}

	private void showDetail(){
		final Row row = rowsList.getSelectedValue();
		detailBody = switch(row){
			case ActionRow a -> escape(a.action().description());
			case HelpRow h -> escape(I18N.t("assistant.help.detail")) + "<br><br>" + escape(h.entry().page())
				+ (h.entry().heading() != null? " &gt; " + escape(h.entry().heading()): "");
			case MenuRow m -> escape(m.command().fullPath()) + (m.command().shortcut().isEmpty()? "": "<br><br>"
				+ escape(I18N.tf("assistant.menu.shortcut", m.command().shortcut())));
			case DiagnosticRow d -> escape(d.diagnostic().explanation()) + recordsOf(d.diagnostic()) + keyHints(d.diagnostic());
			case null, default -> null;
		};
		applyDetail();
	}

	/**
	 * Sets the text of the detail so that it wraps at the width the label really has (the user can resize the window), and makes the
	 * window taller if the text needs it.
	 */
	private void applyDetail(){
		
		detailLabelWidth = detailLabel.getWidth();
		detailLabel.setText(detailBody == null? StringUtils.SPACE: "<html><body>" + detailBody + "</body></html>");
		growToFitDetail();
	}

	/** A long detail makes the palette taller: the list keeps its room. The palette never gets smaller while it is open. */
	private void growToFitDetail(){
		if(!isDisplayable())
			return;

		final int needed = getContentPane().getPreferredSize().height;
		if(needed <= getHeight())
			return;

		//only the height changes: the width is the user's (the preferred one follows the longest row of the list)
		setSize(getWidth(), needed);
		//it stays inside the screen
		final Rectangle screen = getGraphicsConfiguration().getBounds();
		if(getY() + getHeight() > screen.y + screen.height)
			setLocation(getX(), Math.max(screen.y, screen.y + screen.height - getHeight()));
		revalidate();
	}


	private static String severityId(final Diagnostic.Severity severity){
		return "s:" + severity.name();
	}

	private static String kindId(final Diagnostic diagnostic){
		return "k:" + diagnostic.severity().name() + ":" + diagnostic.kind();
	}

	/**
	 * Whether a heading shows what is under it: everything starts collapsed, and the user can change
	 * either. While something is searched everything starts open, so that what matches is not hidden (the user can close a heading).
	 */
	private boolean isOpen(final String id){
		return (searchField.getText().isBlank()? toggled.contains(id): !closedWhileSearching.contains(id));
	}

	/** Opens or closes the selected heading (during a search it closes what is open, and opens it again). */
	void toggleSelected(){
		catchUp();
		if(!(rowsList.getSelectedValue() instanceof Header header) || !header.isCollapsible())
			return;

		//the list stays where it is: it is rebuilt, but the user keeps the view and the heading they chose, and only what is under it
		//opens or closes
		final JViewport viewport = (JViewport)SwingUtilities.getAncestorOfClass(JViewport.class, rowsList);
		final Point position = (viewport != null? viewport.getViewPosition(): null);

		final Set<String> changed = (searchField.getText().isBlank()? toggled: closedWhileSearching);
		if(!changed.remove(header.id()))
			changed.add(header.id());
		refresh();
		for(int i = 0; i < rowsModel.size(); i ++)
			if(rowsModel.get(i) instanceof Header h && header.id().equals(h.id())){
				rowsList.setSelectedIndex(i);
				break;
			}
		if(viewport != null){
			viewport.setViewPosition(position);
			//the list is laid out again after the change: the position is set again when it is
			SwingUtilities.invokeLater(() -> viewport.setViewPosition(position));
		}
	}

	/** @return the rows as text, to look at what the palette lists: a heading is {@code [id open title]}, a finding its title */
	List<String> rows(){
		final List<String> rows = new ArrayList<>();
		for(final Object row : Collections.list(rowsModel.elements()))
			rows.add(switch(row){
				case Header h -> "[" + h.id() + (h.open()? " open ": " closed ") + h.title() + "]";
				case DiagnosticRow d -> d.diagnostic().title();
				case ActionRow a -> a.action().title();
				case MenuRow m -> m.command().fullPath();
				case HelpRow h -> "help:" + h.entry().location();
				default -> row.toString();
			});
		return rows;
	}

	/** @return the text of the detail of the selected row (HTML), to look at what the palette says about it */
	String detail(){
		return detailBody;
	}

	/** Types a text in the search field, to look at what the palette lists for it. */
	void type(final String text){
		searchField.setText(text);
		refresh();
	}

	/** Runs the selected row, as {@code Enter} does. */
	void runSelectedRow(){
		runSelected(0);
	}

	int selectedIndex(){
		return rowsList.getSelectedIndex();
	}

	void select(final int index){
		rowsList.setSelectedIndex(index);
	}

	/** @return where the palette is now (the query, the view and the selection), to come back to it after an action */
	private State currentState(){
		return new State(searchField.getText(), searchModes(), showIgnored, switch(rowsList.getSelectedValue()){
			case DiagnosticRow d -> ResearchAssistantService.identity(d.diagnostic());
			case null, default -> null;
		}, rowsList.getSelectedIndex(), Set.copyOf(toggled), selectedOnlyCheckBox.isSelected(), selectedCategory());
	}

	/**
	 * Saves all the findings (the ones to look at, then the ones the user ignored, marked as such) as a CSV file, to work on them outside
	 * the application. The palette stays open. Nothing is changed in the research.
	 */
	private void exportFindings(){
		final List<Diagnostic> found = diagnostics;
		if(found == null || found.isEmpty())
			return;

		final IgnoredFindings.Split split = service.ignoredFindings().split(context.scope(), found);
		final List<FindingsExport.Entry> entries = new ArrayList<>(found.size());
		split.active().forEach(d -> entries.add(new FindingsExport.Entry(d, false)));
		split.ignored().forEach(d -> entries.add(new FindingsExport.Entry(d, true)));

		//a table (CSV) to filter and sort, or a page (HTML) to read and to send
		final FileNameExtensionFilter csv = new FileNameExtensionFilter(I18N.t("assistant.export.format.csv"), "csv");
		final FileNameExtensionFilter html = new FileNameExtensionFilter(I18N.t("assistant.export.format.html"), "html", "htm");
		final JFileChooser chooser = new JFileChooser();
		chooser.setDialogTitle(I18N.t("assistant.export"));
		chooser.setAcceptAllFileFilterUsed(false);
		chooser.addChoosableFileFilter(csv);
		chooser.addChoosableFileFilter(html);
		chooser.setFileFilter(csv);
		chooser.setSelectedFile(new File("assistant-findings.csv"));
		//the name follows the format the user chooses, until they type their own
		chooser.addPropertyChangeListener(JFileChooser.FILE_FILTER_CHANGED_PROPERTY, e -> {
			final File selected = chooser.getSelectedFile();
			if(selected != null && selected.getName().startsWith("assistant-findings."))
				chooser.setSelectedFile(new File("assistant-findings." + (chooser.getFileFilter() == html? "html": "csv")));
		});
		if(chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION)
			return;

		File file = chooser.getSelectedFile();
		final String lowerName = file.getName().toLowerCase(Locale.ROOT);
		if(!lowerName.endsWith(".csv") && !lowerName.endsWith(".html") && !lowerName.endsWith(".htm"))
			file = new File(file.getParentFile(), file.getName() + (chooser.getFileFilter() == html? ".html": ".csv"));
		if(file.exists() && MessageDialogs.confirm(this, I18N.tf("assistant.export.overwrite", file.getName()),
				I18N.t("assistant.export"), JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION)
			return;

		//the file is written away from the event dispatch thread; the outcome is reported on it
		final File target = file;
		CompletableFuture.runAsync(() -> {
			try{
				FindingsExport.writeAs(target.toPath(), entries);
			}
			catch(final IOException ioe){
				throw new UncheckedIOException(ioe);
			}
		}).whenComplete((ignored, error) -> SwingUtilities.invokeLater(() -> {
			if(error == null)
				SavedFileNotice.show(this, I18N.t("assistant.export"), I18N.tf("assistant.export.done", entries.size(), target.getName()), target);
			else{
				final Throwable cause = (error.getCause() != null? error.getCause(): error);
				LOGGER.warn("Cannot export the findings: {}", cause.toString());
				MessageDialogs.show(this, I18N.t("assistant.export.error") + "\n" + cause.getMessage(), I18N.t("assistant.export"),
					JOptionPane.ERROR_MESSAGE);
			}
		}));
	}

	/**
	 * Shows where the records of the selected finding are used (the records that point to them). The palette closes first, as for the
	 * actions of a finding, and comes back if what the user did in the meantime changed the findings.
	 */
	private void showWhereUsed(){
		if(!(rowsList.getSelectedValue() instanceof DiagnosticRow row) || row.diagnostic().recordIds().isEmpty())
			return;

		final List<Diagnostic> before = diagnostics;
		final State state = currentState();
		final DiagnosticAction action = new WhereUsedAction(row.diagnostic().recordIds());
		dispose();
		SwingUtilities.invokeLater(() -> {
			action.execute(context);
			service.reopenIfChanged(context, before, state);
		});
	}

	/**
	 * Runs an action of the selected row: the first one with Enter, the second one (if any) with Ctrl+Enter, the third one with
	 * Ctrl+Shift+Enter, the fourth one with Ctrl+Alt+Enter. A command has only the first one, a finding has the ones of
	 * {@link DiagnosticActions}. A heading that can be collapsed opens or closes instead.
	 */
	private void runSelected(final int index){
		catchUp();
		//a heading that can be collapsed opens or closes
		if(rowsList.getSelectedValue() instanceof Header header && header.isCollapsible()){
			toggleSelected();
			return;
		}

		final List<Diagnostic> before = diagnostics;
		final State state = currentState();
		final Runnable run = switch(rowsList.getSelectedValue()){
			case ActionRow a when index == 0 -> () -> a.action().execute(context);
			case MenuRow m when index == 0 -> m.command()::run;
			case HelpRow h when index == 0 -> {
				final Window owner = SwingAssistantContext.owner(context);
				yield () -> HelpBrowserDialog.show(owner, h.entry().location());
			}
			case DiagnosticRow d -> {
				final List<DiagnosticAction> actions = DiagnosticActions.of(d.diagnostic());
				//the editor the action opens is modal: when it returns the user is done, and the findings may have changed
				final DiagnosticAction chosen = DiagnosticActions.forSlot(actions, index);
				if(chosen != null)
					count(d.diagnostic(), AssistantStatistics.Event.ACTED);
				yield (chosen != null
					? () -> {
						chosen.execute(context);
						service.reopenIfChanged(context, before, state);
					}
					: null);
			}
			case null, default -> null;
		};
		if(run == null)
			return;

		dispose();
		//the palette is closed first, so that the action can open its own dialog over the editor
		SwingUtilities.invokeLater(run);
	}


	private static JLabel render(final JList<? extends Row> list, final Row row, final boolean selected){
		final JLabel label = new JLabel();
		label.setOpaque(true);
		label.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));
		label.setBackground(selected? list.getSelectionBackground(): list.getBackground());
		label.setForeground(selected? list.getSelectionForeground(): list.getForeground());
		switch(row){
			case Header h -> {
				//a heading that can be collapsed says what a click does; a kind of finding is indented under its severity
				if(h.isCollapsible())
					label.setIcon(SymbolIcon.of(h.open()? Symbol.SMALL_DOWN: Symbol.SMALL_RIGHT));
				label.setText(h.title());
					//the arrow too is indented, not only the text
					if(h.id() != null && h.id().startsWith("k:"))
						label.setBorder(ComponentOrientations.emptyBorder(2, 6 + 20, 2, 6));
				label.setFont(label.getFont().deriveFont(Font.BOLD));
				//the headings of the severities (errors, warnings, information) are in the full color of the text, the ones under them in
				//the muted one, so that the two levels are told apart at a glance; a selected heading keeps the color of the selection
				if(!selected)
					label.setForeground(UIManager.getColor(h.id() != null && h.id().startsWith("s:")
						? "Label.foreground": "Label.disabledForeground"));
			}
			case ActionRow a -> label.setText(a.action().title() + "  ·  " + a.action().category().title());
			case HelpRow h -> label.setText(h.entry().title() + (h.entry().heading() != null? "  ·  " + h.entry().page(): ""));
			case MenuRow m -> label.setText(m.command().title() + "  ·  " + m.command().path()
				+ (m.command().shortcut().isEmpty()? "": "  ·  " + m.command().shortcut()));
			case DiagnosticRow d -> {
				if(d.indented())
						//a finding is indented under the heading of its kind
						label.setBorder(ComponentOrientations.emptyBorder(2, 6 + 44, 2, 6));
					label.setIcon(SymbolIcon.of(severitySymbol(d.diagnostic().severity())));
				label.setText(d.diagnostic().title());
			}
		}
		label.setIconTextGap(4);
		return label;
	}

	/**
	 * The records of a finding, each with its type, what it is about and its identifier, so that every record the finding is about can be
	 * told apart, whether or not the text of the finding names it.
	 *
	 * @return the list, in HTML, with a line before it (empty if the finding is not about records)
	 */
	private String recordsOf(final Diagnostic diagnostic){
		if(diagnostic.recordIds().isEmpty())
			return "";

		final StringBuilder records = new StringBuilder("<br><br><b>").append(escape(I18N.t("assistant.records"))).append("</b>");
		for(final String id : diagnostic.recordIds()){
			final FLEFRecord record = (context.model() != null? context.model().getRecordById(id): null);
			final String text = escape(record != null? OpenRecordsAction.describe(context.model(), record): id);
			//a record that has an editor is a link: it opens
			final boolean editable = (record != null && !OpenRecordsAction.records(context.model(), List.of(id)).isEmpty());
			records.append("<br>• ").append(editable? "<a href=\"" + RECORD_LINK + escape(id) + "\">" + text + "</a>": text);
		}
		return records.toString();
	}

	/** Opens the editor of a record of the detail (the palette closes first, as for the actions, and comes back if something changed). */
	private void openRecord(final String id){
		final FLEFModel model = context.model();
		if(model == null)
			return;

		final List<FLEFRecord> records = OpenRecordsAction.records(model, List.of(id));
		if(records.isEmpty())
			return;

		final List<Diagnostic> before = diagnostics;
		final State state = currentState();
		if(rowsList.getSelectedValue() instanceof DiagnosticRow row)
			count(row.diagnostic(), AssistantStatistics.Event.OPENED);
		dispose();
		SwingUtilities.invokeLater(() -> {
			OpenRecordsAction.open(SwingAssistantContext.owner(context), model, records.getFirst());
			service.reopenIfChanged(context, before, state);
		});
	}

	/**
	 * The keys of a finding: Enter for the first action, Ctrl+Enter (Cmd+Enter on a Mac) for the second one, Ctrl+D to ignore it (or to
	 * show it again, if it is one of the ignored).
	 */
	private String keyHints(final Diagnostic diagnostic){
		final List<DiagnosticAction> actions = DiagnosticActions.of(diagnostic);
		final String[] keys = {"Enter", shortcut("Enter"), shortcut("Shift+Enter"), shortcut("Alt+Enter")};
		final StringBuilder hints = new StringBuilder();
		for(final DiagnosticAction action : actions){
			//the key of an action never changes; Enter also runs the first one when no action has it
			final int slot = action.keySlot();
			final String key = (slot != 0 && action == actions.getFirst() && DiagnosticActions.forSlot(actions, 0) == action
				? keys[0] + ", " + keys[slot]: keys[slot]);
			hints.append("<br><b>").append(escape(I18N.tf("assistant.diagnostic.key", key, action.title()))).append("</b>");
		}
		if(!diagnostic.recordIds().isEmpty())
			hints.append("<br><b>").append(escape(I18N.tf("assistant.diagnostic.key", shortcut("U"), I18N.t("assistant.where_used")))).append("</b>");
		//the main window can show the individual of the finding in its view
		if(service.viewableRecord(context.model(), diagnostic.recordIds()) != null)
			hints.append("<br><b>").append(escape(I18N.tf("assistant.diagnostic.key", shortcut("G"), I18N.t("assistant.show_in_view")))).append("</b>");
		if(diagnostic.isIgnorable()){
			hints.append("<br><b>").append(escape(I18N.tf("assistant.diagnostic.key", shortcut("D"),
				I18N.t(showIgnored? "assistant.restore": "assistant.ignore")))).append("</b>");
			hints.append("<br><b>").append(escape(I18N.tf("assistant.diagnostic.key", shortcut("Shift+D"), I18N.t("assistant.ignore.more"))))
				.append("</b>");
		}
		//an empty line separates the keys from the description
		return (hints.isEmpty()? "": "<br>" + hints);
	}

	/** @return a key with the modifier of the shortcuts of the platform (Ctrl, Cmd on a Mac) */
	private static String shortcut(final String key){
		return (ShortcutRegistry.IS_MAC? "⌘": "Ctrl+") + key;
	}

	private static Symbol severitySymbol(final Diagnostic.Severity severity){
		return switch(severity){
			case ERROR -> Symbol.CROSS;
			case WARNING -> Symbol.WARNING;
			case INFORMATION -> Symbol.INFORMATION;
		};
	}

	private static String escape(final String text){
		if(text == null)
			return "";
		return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

}
