/**
 * Copyright (c) 2020-2022 Mauro Trevisan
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
package io.github.mtrevisan.familylegacy.ui.components.projections.individual;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.individual.IndividualSummary;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.tree.GenealogyRepository;
import io.github.mtrevisan.familylegacy.tree.PartnerCycleListener;
import io.github.mtrevisan.familylegacy.tree.Side;
import io.github.mtrevisan.familylegacy.ui.components.projections.common.BoxPanelType;
import io.github.mtrevisan.familylegacy.ui.components.projections.common.ConnectionStrokes;
import io.github.mtrevisan.familylegacy.ui.components.projections.common.TreeIcons;
import io.github.mtrevisan.familylegacy.ui.components.projections.common.TreeLayout;
import io.github.mtrevisan.familylegacy.ui.helpers.ComponentOrientations;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.ThemedColor;
import net.miginfocom.swing.MigLayout;
import org.apache.commons.lang3.StringUtils;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;


/**
 * Panel representing a couple (two partners) with their biological parent
 * information.
 * <p>
 * The panel is built from three visual pieces: a father panel, a mother
 * panel, and a central group panel between them. Arrow rows above each
 * partner carry navigation shortcuts.
 * <p>
 * <b>Placeholder mode.</b> When the constructor receives a {@code null}
 * model, the panel is built as a placeholder: it uses
 * {@link IndividualPanel#createEmpty(BoxPanelType)} for both partners and
 * skips every data-dependent update. The result is a panel with exactly
 * the same preferred size as a real one, but with no individual data and
 * no listeners. This is what allows empty ancestor slots in the tree to
 * keep the same height as populated slots, so the root individual stays at
 * a fixed vertical position regardless of how many generations of
 * ancestors are actually present in the data.
 */
public class PartnersPanel extends JPanel{

	private static final String PROPERTY_PARTNERS_CYCLE_ENABLED = "enabled";

	// Colors
	private static final Color GROUP_BACKGROUND = ThemedColor.of(Color.WHITE);
	private static final Color BORDER_COLOR = ThemedColor.of(Color.BLACK);
	/** The colour of the indicator of the other parents of a person: it is not the black of the partners. */
	private static final Color PARENT_SET_COLOR = ThemedColor.of(0x1F6E8C);
	/** The indicator of the other partners of a person: two linked rings, in the colour of the text. */
	private static final Icon PARTNER_ICON = new Icon(){
		@Override
		public void paintIcon(final Component c, final Graphics g, final int x, final int y){
			final Graphics2D g2 = (Graphics2D)g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setColor(c != null? c.getForeground(): ThemedColor.of(Color.BLACK));
			g2.drawOval(x, y + 2, 6, 6);
			g2.drawOval(x + 4, y + 2, 6, 6);
			g2.dispose();
		}

		@Override
		public int getIconWidth(){
			return 10;
		}

		@Override
		public int getIconHeight(){
			return 10;
		}
	};
	private static final Icon PARENT_SET_ICON = new Icon(){
		@Override
		public void paintIcon(final Component c, final Graphics g, final int x, final int y){
			final Graphics2D g2 = (Graphics2D)g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setColor(PARENT_SET_COLOR);
			//two parents above, one line to the child below
			g2.fillOval(x, y, 4, 4);
			g2.fillOval(x + 6, y, 4, 4);
			g2.drawLine(x + 2, y + 4, x + 5, y + 9);
			g2.drawLine(x + 8, y + 4, x + 5, y + 9);
			g2.dispose();
		}

		@Override
		public int getIconWidth(){
			return 10;
		}

		@Override
		public int getIconHeight(){
			return 10;
		}
	};

	// Dimensions
	private static final int ASCENDANTS_HEIGHT = 12;
	private static final double ASCENDANTS_ASPECT_RATIO = 3501. / 2662.;
	private static final Dimension ASCENDANTS_SIZE = new Dimension((int)((float)ASCENDANTS_HEIGHT / ASCENDANTS_ASPECT_RATIO), ASCENDANTS_HEIGHT);

	/** Distance between descendants arrow and box. */
	public static final int NAVIGATION_ARROW_SEPARATION = ConnectionStrokes.NAVIGATION_ARROW_SEPARATION;
	public static final int ARROW_HEIGHT = (int)(ASCENDANTS_SIZE.getHeight() + NAVIGATION_ARROW_SEPARATION);

	/** Height of the group line from the bottom of the individual panel [px]. */
	private static final int GROUP_CONNECTION_HEIGHT = 15;
	private static final Dimension GROUP_PANEL_DIMENSION = new Dimension(12, 12);
	public static final int GROUP_EXITING_HEIGHT = GROUP_CONNECTION_HEIGHT - GROUP_PANEL_DIMENSION.height / 2;
	private static final int HALF_PARTNER_SEPARATION = 6;
	public static final int GROUP_SEPARATION = HALF_PARTNER_SEPARATION + GROUP_PANEL_DIMENSION.width
		+ HALF_PARTNER_SEPARATION;
//	/** Distance between ascendants arrow and box. */
//	private static final int NAVIGATION_ASCENDANTS_ARROW_SEPARATION = (NAVIGATION_ARROW_SEPARATION << 1) + 3;

	public static final Stroke CONNECTION_STROKE = ConnectionStrokes.CONNECTION_STROKE;
	public static final Stroke CONNECTION_STROKE_ADOPTED = ConnectionStrokes.CONNECTION_STROKE_ADOPTED;


	// State
	private JPanel groupPanel;
	private IndividualPanel fatherPanel;
	private IndividualPanel motherPanel;
	private JLabel fatherAncestorsLabel;
	private JPanel arrowFatherPanel;
	private JLabel motherAncestorsLabel;
	private JPanel arrowMotherPanel;

	private final GenealogyRepository genealogyRepository;

	private PartnerCycleListener partnerCycleListener;

	// State (partner cycling)
	/** {@code true} when the partner label can be clicked to cycle. */
	private boolean partnerCycleEnabled;
	private JLabel fatherPartnersLabel;
	/** The indicator of the other sets of parents (adoptions) of the father and of the mother: it shows them one after the other. */
	private JLabel fatherParentSetLabel;
	private JLabel motherParentSetLabel;
	private JLabel motherPartnersLabel;
	private List<String> fatherPartnerIds = List.of();
	private List<String> motherPartnerIds = List.of();
	private int fatherPartnerIndex = -1;
	private int motherPartnerIndex = -1;

	private final BoxPanelType boxType;
	private TreeLayout treeLayout;
	private boolean showAncestors;

	private IndividualSummary father;
	private IndividualSummary mother;

	private final FLEFModel model;


	public static PartnersPanel create(final BoxPanelType boxType, final TreeLayout treeLayout, final FLEFModel model,
			final GenealogyRepository genealogyRepository){
		return new PartnersPanel(boxType, treeLayout, model, genealogyRepository);
	}

	/**
	 * Creates a placeholder panel with no model, no data, and no listeners.
	 * The panel has exactly the same preferred size as a real one, so it can
	 * fill an empty ancestor slot without collapsing the row height.
	 *
	 * @param boxType    the panel type (PRIMARY or SECONDARY)
	 * @param treeLayout the tree orientation
	 * @return a placeholder panel
	 */
	public static PartnersPanel createEmpty(final BoxPanelType boxType, final TreeLayout treeLayout){
		return new PartnersPanel(boxType, treeLayout, null, null);
	}


	private PartnersPanel(final BoxPanelType boxType, final TreeLayout treeLayout, final FLEFModel model,
			final GenealogyRepository genealogyRepository){
		this.boxType = boxType;
		this.treeLayout = treeLayout;

		this.model = model;
		this.genealogyRepository = genealogyRepository;

		initComponents();

//		attachPopupMenu();

//		installMouseListeners();
	}


	private boolean collapsed;


	private void initComponents(){
		// When no model is provided, use empty individual panels for both
		// partners. The rest of the layout is built identically, so the
		// placeholder ends up with the same preferred size as a real panel.
		if(model == null){
			final boolean isVertical = (treeLayout == TreeLayout.VERTICAL);

			// Combine layout constraints dynamically based on direction
			final String colConstraints = (isVertical? "[grow,fill]": "[leading]");
			final String rowConstraints = (isVertical
				? (TreeIcons.ARROW_SIZE.getHeight() + NAVIGATION_ARROW_SEPARATION) + "[bottom]"
				: "[bottom,grow]");

			setLayout(new MigLayout("ins 0", colConstraints, rowConstraints));
			setOpaque(false);

			// Direct addition of the empty component
			final JLabel label = new JLabel();
			final Dimension size = IndividualPanel.getDimension(boxType);
			label.setPreferredSize(size);
			label.setMaximumSize(size);
			add(label, (isVertical? "trailing": StringUtils.EMPTY));

			return;
		}


		fatherPanel = IndividualPanel.create(boxType, model);
		motherPanel = IndividualPanel.create(boxType, model);

		groupPanel = new JPanel();
		groupPanel.setMinimumSize(GROUP_PANEL_DIMENSION);
		groupPanel.setMaximumSize(GROUP_PANEL_DIMENSION);
		groupPanel.setBackground(GROUP_BACKGROUND);
		groupPanel.setBorder(BorderFactory.createDashedBorder(BORDER_COLOR));

		fatherPartnersLabel = new JLabel();
		//the indicators are as wide as their content and hug the outer edge, so they stay clear of the vertical segment of the couple
		fatherPartnersLabel.setHorizontalAlignment(SwingConstants.LEADING);
		fatherPartnersLabel.setIcon(PARTNER_ICON);
		fatherPartnersLabel.setIconTextGap(2);
		fatherPartnersLabel.setFont(fatherPartnersLabel.getFont().deriveFont(Font.PLAIN, 9f));
		fatherPartnersLabel.setVisible(false);
		fatherParentSetLabel = createParentSetLabel(Side.LEFT);
		fatherAncestorsLabel = new JLabel();
		fatherAncestorsLabel.setPreferredSize(TreeIcons.ARROW_SIZE);
		final JPanel arrow1Panel = new JPanel(new MigLayout("ins 0,hidemode 3",
			"[]0[]" + NAVIGATION_ARROW_SEPARATION + "[trailing,grow]", "[]"));
		arrow1Panel.add(fatherPartnersLabel, "leading");
		arrow1Panel.add(fatherParentSetLabel, "leading");
		arrow1Panel.add(fatherAncestorsLabel, "trailing");
		arrow1Panel.setOpaque(false);

		attachCycleHandler(fatherPartnersLabel, Side.LEFT);

		arrowFatherPanel = new JPanel(new MigLayout("ins 0",
			"[grow,fill]",
			"[" + TreeIcons.ARROW_SIZE.height + "]" + NAVIGATION_ARROW_SEPARATION + "[]"));
		arrowFatherPanel.add(arrow1Panel, "wrap");
		arrowFatherPanel.add(fatherPanel, "trailing");
		arrowFatherPanel.setOpaque(false);

		motherPartnersLabel = new JLabel();
		motherPartnersLabel.setHorizontalAlignment(SwingConstants.TRAILING);
		motherPartnersLabel.setIcon(PARTNER_ICON);
		motherPartnersLabel.setIconTextGap(2);
		motherPartnersLabel.setFont(motherPartnersLabel.getFont().deriveFont(Font.PLAIN, 9f));
		motherPartnersLabel.setVisible(false);
		motherParentSetLabel = createParentSetLabel(Side.RIGHT);
		motherAncestorsLabel = new JLabel();
		motherAncestorsLabel.setPreferredSize(TreeIcons.ARROW_SIZE);
		final JPanel arrow2Panel = new JPanel(new MigLayout("ins 0,hidemode 3",
			"[]" + NAVIGATION_ARROW_SEPARATION + "[trailing,grow]0[]", "[]"));
		arrow2Panel.add(motherAncestorsLabel);
		arrow2Panel.add(motherPartnersLabel, "trailing");
		arrow2Panel.add(motherParentSetLabel, "trailing");
		arrow2Panel.setOpaque(false);

		attachCycleHandler(motherPartnersLabel, Side.RIGHT);

		arrowMotherPanel = new JPanel(new MigLayout("ins 0",
			"[grow,fill]",
			"[" + TreeIcons.ARROW_SIZE.height + "]" + NAVIGATION_ARROW_SEPARATION + "[]"));
		arrowMotherPanel.add(arrow2Panel, "wrap");
		arrowMotherPanel.add(motherPanel, "leading");
		arrowMotherPanel.setOpaque(false);

		setOpaque(false);

		applyLayoutConstraints();
	}

	private JLabel createParentSetLabel(final Side side){
		final JLabel label = new JLabel();
		label.setForeground(PARENT_SET_COLOR);
		label.setIcon(PARENT_SET_ICON);
		label.setIconTextGap(2);
		label.setFont(label.getFont().deriveFont(Font.BOLD, 9f));
		label.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		//as wide as its content, next to the partners indicator and away from the vertical segment of the couple
		label.setBorder(ComponentOrientations.emptyBorder(0, (side == Side.LEFT? 6: 0), 0, (side == Side.RIGHT? 6: 0)));
		label.setHorizontalAlignment(side == Side.LEFT? SwingConstants.LEADING: SwingConstants.TRAILING);
		label.setVisible(false);
		onClick(label, () -> {
			final IndividualSummary person = (side == Side.LEFT? father: mother);
			if(genealogyRepository != null && person != null && !person.isEmpty())
				//the tree is told by the repository, and shows the next set of parents of the person
				genealogyRepository.cycleParentSet(person.getId());
		});
		return label;
	}

	/**
	 * Runs the action when the left button is pressed and released over the label. It does not wait for the {@code mouseClicked} event, that
	 * the toolkit does not send when the pointer moves a little between the press and the release (a touchpad, a shaky hand): the first
	 * click on the indicator would do nothing.
	 */
	private static void onClick(final JLabel label, final Runnable action){
		label.addMouseListener(new MouseAdapter(){
			private boolean pressed;


			@Override
			public void mousePressed(final MouseEvent e){
				pressed = SwingUtilities.isLeftMouseButton(e);
			}

			@Override
			public void mouseReleased(final MouseEvent e){
				final boolean click = (pressed && SwingUtilities.isLeftMouseButton(e) && label.contains(e.getPoint()));
				pressed = false;
				if(click)
					action.run();
			}
		});
	}

	/**
	 * Shows, beside a person that has been taken in by other parents than the ones by birth, which set of parents is shown and how many
	 * there are ({@code 2/3}); the tooltip lists them all.
	 */
	private void updateParentSetLabel(final JLabel label, final IndividualSummary person){
		final List<GenealogyRepository.ParentSet> sets = (genealogyRepository != null && person != null && !person.isEmpty()
			? genealogyRepository.getParentSets(person.getId())
			: List.of());
		if(sets.size() < 2){
			label.setText(StringUtils.EMPTY);
			label.setToolTipText(null);
			label.setVisible(false);
			return;
		}

		final int shown = genealogyRepository.getParentSetIndex(person.getId());
		//always "which one of how many" (the first is the one by birth): the number only changes when the person is clicked
		label.setText(I18N.tf("panel.parent_sets.badge", shown + 1, sets.size()));

		final StringBuilder sb = new StringBuilder("<html>").append(escapeHtml(I18N.t("panel.parent_sets.tooltip")));
		for(int i = 0, size = sets.size(); i < size; i ++){
			final GenealogyRepository.ParentSet set = sets.get(i);
			final StringBuilder names = new StringBuilder();
			for(final FLEFRecord parent : set.parents()){
				final IndividualSummary data = genealogyRepository.getIndividualData(parent);
				if(!names.isEmpty())
					names.append(" + ");
				names.append(data != null && data.hasName()? data.getNameText(): parent.getId());
			}
			final String type = (set.biological()
				? I18N.t("panel.parent_sets.birth")
				: I18N.t("enum.relationship.type." + set.relationshipType()));
			//the number is the one of the badge, the set that is shown is in bold (no symbol: the font of a tooltip may not have it)
			final String line = (i + 1) + "/" + size + " " + escapeHtml(type) + ": " + escapeHtml(names.toString());
			sb.append("<br>").append(i == shown? "<b>" + line + "</b>": line);
		}
		label.setToolTipText(sb.append("</html>").toString());
		label.setVisible(true);
	}

	private void attachCycleHandler(final JLabel label, final Side side){
		onClick(label, () -> {
			if(label.getClientProperty(PROPERTY_PARTNERS_CYCLE_ENABLED) == Boolean.TRUE)
				cyclePartner(side);
		});
	}

	/**
	 * Returns the IDs of every partner of {@code person}, across all spouse /
	 * union relationship types. Handles both subject and object directions
	 * and de-duplicates the result, since the same couple may appear with
	 * several relationship types (e.g. civil_spouse + religious_spouse).
	 */
	private List<String> findPartnerIds(final IndividualSummary person){
		if(person == null || person.isEmpty() || genealogyRepository == null)
			return List.of();

		return genealogyRepository.getPartnerIds(person.getId());
	}

	private void updatePartnerLists(){
		if(model == null || fatherPartnersLabel == null)
			return;

		fatherPartnerIds = findPartnerIds(father);
		motherPartnerIds = findPartnerIds(mother);

		fatherPartnerIndex = indexOf(fatherPartnerIds, mother);
		motherPartnerIndex = indexOf(motherPartnerIds, father);

		updatePartnerLabel(fatherPartnersLabel, fatherPartnerIds, fatherPartnerIndex);
		updatePartnerLabel(motherPartnersLabel, motherPartnerIds, motherPartnerIndex);
	}

	private static int indexOf(final List<String> ids, final IndividualSummary target){
		if(target == null)
			return -1;

		final String targetId = target.getId();
		for(int i = 0, size = ids.size(); i < size; i ++)
			if(Objects.equals(targetId, ids.get(i)))
				return i;
		return -1;
	}

	private void updatePartnerLabel(final JLabel label, final List<String> ids, final int index){
		final boolean canCycle = (index >= 0 && ids.size() > 1);
		label.putClientProperty(PROPERTY_PARTNERS_CYCLE_ENABLED, canCycle);
		label.setCursor(Cursor.getPredefinedCursor(partnerCycleEnabled && canCycle? Cursor.HAND_CURSOR: Cursor.DEFAULT_CURSOR));

		if(canCycle){
			label.setText((index + 1) + "/" + ids.size());
			label.setToolTipText(partnersTooltip(ids, index));
			label.setVisible(true);
		}
		else{
			label.setText(StringUtils.EMPTY);
			label.setToolTipText(null);
			label.setVisible(false);
		}
	}

	/** The list of the partners, the one that is shown in bold. */
	private String partnersTooltip(final List<String> ids, final int index){
		final StringBuilder sb = new StringBuilder("<html>")
			.append(escapeHtml(I18N.tf((partnerCycleEnabled? "panel.partners.cycle.click.tooltip": "panel.partners.cycle.tooltip"),
				ids.size())));
		for(int i = 0, size = ids.size(); i < size; i ++){
			final FLEFRecord record = model.getRecordById(ids.get(i));
			final IndividualSummary data = (record != null && genealogyRepository != null? genealogyRepository.getIndividualData(record): null);
			final String line = (i + 1) + "/" + size + " " + escapeHtml(data != null && data.hasName()? data.getNameText(): ids.get(i));
			sb.append("<br>").append(i == index? "<b>" + line + "</b>": line);
		}
		return sb.append("</html>").toString();
	}

	private void cyclePartner(final Side anchorSide){
		if(!partnerCycleEnabled)
			return;

		final List<String> ids = (anchorSide == Side.LEFT? fatherPartnerIds: motherPartnerIds);
		final int currentIndex = (anchorSide == Side.LEFT? fatherPartnerIndex: motherPartnerIndex);
		if(ids.size() <= 1 || currentIndex < 0)
			return;

		final int nextIndex = (currentIndex + 1) % ids.size();
		final IndividualSummary newPartner = genealogyRepository.getIndividualData(ids.get(nextIndex));
		if(newPartner == null)
			return;

		if(partnerCycleListener != null)
			partnerCycleListener.onPartnerCycled(anchorSide, newPartner);
	}

	private void applyLayoutConstraints(){
		if(model == null)
			return;

		removeAll();

		if(treeLayout == TreeLayout.VERTICAL){
			setLayout(new MigLayout("ins 0,hidemode 3",
				"[trailing,grow]" + HALF_PARTNER_SEPARATION + "[center,grow]" + HALF_PARTNER_SEPARATION + "[leading,grow]",
				"[bottom]"));
			add(arrowFatherPanel, "trailing,grow");
			add(groupPanel, "gapbottom " + GROUP_EXITING_HEIGHT);
			add(arrowMotherPanel, "leading,grow");
		}
		else{
			// In horizontal orientation the mother panel has the navigation
			// arrows above the box, so the top of the box sits ARROW_HEIGHT
			// pixels below the top of the panel. To center the group square
			// between the two boxes (not between the two panels) we shift it
			// down by half the arrow height: the gap above the square grows by
			// ARROW_HEIGHT/2 and the gap below shrinks by the same amount,
			// keeping the total distance between the two boxes unchanged.
			// MigLayout allows negative row gaps: the small overlap here falls
			// in the empty arrow region of the mother panel and is not visible.
			final int halfArrows = ARROW_HEIGHT / 2;
			final int gapAbove = HALF_PARTNER_SEPARATION + halfArrows;
			final int gapBelow = HALF_PARTNER_SEPARATION - halfArrows;

			setLayout(new MigLayout("ins 0,hidemode 3",
				"[leading]",
				"[bottom,grow]" + gapAbove + "[center]" + gapBelow + "[top,grow]"));
			add(arrowFatherPanel, "wrap");
			add(groupPanel, "gapbefore " + GROUP_EXITING_HEIGHT + ",wrap");
			add(arrowMotherPanel, "grow");
		}
	}

	@Override
	protected final void paintComponent(final Graphics g){
		if(groupPanel == null || !groupPanel.isVisible())
			return;

		if(g instanceof Graphics2D && arrowFatherPanel != null && arrowMotherPanel != null){
			final Graphics2D g2 = (Graphics2D)g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

			g2.setStroke(CONNECTION_STROKE);

			if(treeLayout == TreeLayout.VERTICAL){
				final int xFrom = arrowFatherPanel.getX() + arrowFatherPanel.getWidth();
				final int xTo = arrowMotherPanel.getX();
				final int y = arrowFatherPanel.getY() + arrowFatherPanel.getHeight() - GROUP_CONNECTION_HEIGHT;

				// Horizontal connection line between partners
				g2.drawLine(xFrom, y,
					xTo, y);
			}
			else{
				final int x = arrowFatherPanel.getX() + GROUP_CONNECTION_HEIGHT;
				final int yFrom = arrowFatherPanel.getY() + arrowFatherPanel.getHeight();
				final int yTo = arrowMotherPanel.getY() + ARROW_HEIGHT;

				// Vertical connection line between partners
				g2.drawLine(x, yFrom,
					x, yTo);
			}

			//for test purposes
//			pointTest(g2);

			g2.dispose();
		}
	}

	private void pointTest(final Graphics2D g2){
		final Point enterPoint1 = getPaintingFatherEnterPoint();
		GUIHelper.drawX(g2, enterPoint1);

		final Point enterPoint2 = getPaintingMotherEnterPoint();
		GUIHelper.drawX(g2, enterPoint2);

		final Point exitPoint = getPaintingExitPoint();
		GUIHelper.drawX(g2, exitPoint);
	}


	public final IndividualPanel getFatherPanel(){
		return fatherPanel;
	}

	public IndividualSummary getFatherData(){
		return (fatherPanel != null? fatherPanel.getData(): null);
	}

	public final IndividualPanel getMotherPanel(){
		return motherPanel;
	}

	public IndividualSummary getMotherData(){
		return (motherPanel != null? motherPanel.getData(): null);
	}


	/**
	 * Attaches the given listener and popup factory to both partner panels.
	 * <p>
	 * On a placeholder (no model), this method is a no-op, because
	 * placeholders have no interactive content and no backing records.
	 */
	public PartnersPanel withListener(final IndividualListener listener,
			final EntityPopupMenuFactory<IndividualPanel, IndividualListener> factory){
		if(model == null)
			return this;

		fatherPanel.withListener(listener, factory);
		motherPanel.withListener(listener, factory);

		return this;
	}

	public PartnersPanel withPartnerCycleListener(final PartnerCycleListener listener){
		this.partnerCycleListener = listener;

		return this;
	}

	/**
	 * Enables or disables the partner-cycle interaction. When disabled, the
	 * partner label is hidden, no hand cursor is set, and a click on it does
	 * nothing. Typically {@code true} only on the root couple of the tree.
	 *
	 * @param enabled the desired state
	 * @return this panel, for chaining
	 */
	public PartnersPanel withPartnerCycleEnabled(final boolean enabled){
		if(partnerCycleEnabled != enabled){
			partnerCycleEnabled = enabled;

			updatePartnerLists();
		}

		return this;
	}

	public PartnersPanel withTreeLayout(final TreeLayout treeLayout){
		if(this.treeLayout != treeLayout){
			this.treeLayout = treeLayout;

			applyLayoutConstraints();

			updateData();
		}
		return this;
	}

	/**
	 * Sets the biological parents of this couple.
	 * <p>
	 * On a placeholder (no model), this method is a no-op.
	 */
	public PartnersPanel withBiologicalParents(final IndividualSummary father, final IndividualSummary mother){
		this.father = father;
		this.mother = mother;

		updateData();

		return this;
	}

	/**
	 * Configures whether ancestor arrows should be displayed above the partner panels.
	 *
	 * @param showAncestors {@code true} to display ancestor arrows if parents exist, {@code false} to hide them
	 * @return this panel, for chaining
	 */
	public PartnersPanel withShowAncestors(final boolean showAncestors){
		this.showAncestors = showAncestors;

		return this;
	}

	/**
	 * Configures whether the collapse badge should be suppressed and never displayed.
	 *
	 * @param suppressCollapseBadge {@code true} to hide the badge regardless of occurrence count
	 * @return this panel, for chaining
	 */
	public PartnersPanel withSuppressCollapseBadge(final boolean suppressCollapseBadge){
		//a placeholder has no partner panels
		if(fatherPanel != null)
			fatherPanel.withSuppressCollapseBadge(suppressCollapseBadge);
		if(motherPanel != null)
			motherPanel.withSuppressCollapseBadge(suppressCollapseBadge);

		revalidate();
		repaint();

		return this;
	}

	/**
	 * Shows the marriages (civil, religious, ...) of the couple, with date and place, in the tooltip of the union box; the border is
	 * dashed when there is none.
	 */
	private void updateUnionTooltip(){
		final List<GenealogyRepository.UnionMarriage> marriages = (genealogyRepository != null && father != null && mother != null
			&& !father.isEmpty() && !mother.isEmpty()
			? genealogyRepository.getUnionMarriages(father.getId(), mother.getId())
			: List.of());

		if(marriages.isEmpty()){
			groupPanel.setToolTipText(null);
			groupPanel.setBorder(BorderFactory.createDashedBorder(BORDER_COLOR));
			return;
		}

		final StringBuilder sb = new StringBuilder("<html>");
		for(int i = 0, size = marriages.size(); i < size; i ++){
			final GenealogyRepository.UnionMarriage marriage = marriages.get(i);
			if(i > 0)
				sb.append("<br>");
			final String label = (StringUtils.isNotBlank(marriage.description())
				? marriage.description()
				: I18N.t("enum.event.type.marriage"));
			sb.append("<b>").append(escapeHtml(label)).append("</b>: ")
				.append(escapeHtml(StringUtils.defaultIfBlank(marriage.date(), "?")));
			if(StringUtils.isNotBlank(marriage.place()))
				sb.append(", ").append(escapeHtml(marriage.place()));
		}
		groupPanel.setToolTipText(sb.append("</html>").toString());
		groupPanel.setBorder(BorderFactory.createLineBorder(BORDER_COLOR));
	}

	private static String escapeHtml(final String text){
		return text.replace("&", "&amp;")
			.replace("<", "&lt;")
			.replace(">", "&gt;");
	}

	private void updateData(){
		if(model == null)
			return;

		//undo the collapse applied to a childless couple, in case this panel is reused
		if(collapsed){
			collapsed = false;

			fatherPanel.setVisible(true);
			motherPanel.setVisible(true);
			arrowFatherPanel.setVisible(true);
			arrowMotherPanel.setVisible(true);
			groupPanel.setVisible(true);
			applyLayoutConstraints();
		}

		fatherPanel.withIndividualData(father);
		motherPanel.withIndividualData(mother);


		updatePartnerLists();
		updateParentSetLabel(fatherParentSetLabel, father);
		updateParentSetLabel(motherParentSetLabel, mother);


		updateUnionTooltip();


		final boolean fatherHasAncestors = (showAncestors && father != null && father.hasParents());
		final boolean motherHasAncestors = (showAncestors && mother != null && mother.hasParents());
		fatherAncestorsLabel.setIcon(fatherHasAncestors? TreeIcons.ancestors(treeLayout): null);
		motherAncestorsLabel.setIcon(motherHasAncestors? TreeIcons.ancestors(treeLayout): null);

		final boolean hasFather = (father != null && !father.isEmpty());
		final boolean hasMother = (mother != null && !mother.isEmpty());
		//a missing partner or parent is not shown as an empty box (the missing one is added from the menu of the person that is there), and a
		//primary couple without children is only the person and the partner
		final boolean childlessPrimary = (isPrimaryBox() && hasFather && hasMother
			&& !fatherPanel.getData().hasChildren() && !motherPanel.getData().hasChildren());
		if(!hasFather || !hasMother || childlessPrimary){
			collapsed = true;
			if(!hasFather)
				fatherPanel.setVisible(false);
			if(!hasMother)
				motherPanel.setVisible(false);

			// Hide empty partner panels so hidemode 3 collapses their layout space
			arrowFatherPanel.setVisible(hasFather);
			arrowMotherPanel.setVisible(hasMother);

			// Hide group connector if there isn't a couple
			groupPanel.setVisible(hasFather && hasMother);

			if(hasFather && hasMother){
				if(treeLayout == TreeLayout.VERTICAL){
					final MigLayout collapsedLayout = new MigLayout("ins 0,hidemode 3",
						"[trailing]" + HALF_PARTNER_SEPARATION + "[center]" + HALF_PARTNER_SEPARATION + "[leading]",
						"[bottom]");
					//(the constraints of a component belong to the layout manager: a new one forgets them, and the union square would sit on
					//the bottom of the boxes instead of on the line between them, so the components are added again with theirs)
					removeAll();
					setLayout(collapsedLayout);
					add(arrowFatherPanel, "trailing,grow");
					add(groupPanel, "gapbottom " + GROUP_EXITING_HEIGHT);
					add(arrowMotherPanel, "leading,grow");
				}
			}
			else
				setLayout(new MigLayout("ins 0,hidemode 3",
					"[center,shrink 0]",
					"[bottom]"));
		}
	}


	/**
	 * Finds the nearest PartnersPanel ancestor, if any.
	 *
	 * @param parent the component to start searching from
	 * @return the PartnersPanel ancestor, or {@code null} if none
	 */
	public static PartnersPanel findContainingPartnersPanel(Component parent){
		while(parent != null && !(parent instanceof PartnersPanel))
			parent = parent.getParent();
		return (PartnersPanel)parent;
	}


	private boolean isPrimaryBox(){
		return (boxType == BoxPanelType.PRIMARY);
	}

	public final Point getPaintingFatherEnterPoint(){
		final Point p;
		if(treeLayout == TreeLayout.VERTICAL)
			p = fatherPanel.getPaintingVerticalEnterPoint();
		else
			p = new Point(fatherPanel.getWidth(), (fatherPanel.getHeight() - 1) / 2);
		return SwingUtilities.convertPoint(fatherPanel, p, this);
	}

	public final Point getPaintingMotherEnterPoint(){
		final Point p;
		if(treeLayout == TreeLayout.VERTICAL)
			p = motherPanel.getPaintingVerticalEnterPoint();
		else
			p = new Point(motherPanel.getWidth(), (motherPanel.getHeight() - 1) / 2);
		return SwingUtilities.convertPoint(motherPanel, p, this);
	}

	/** @return the point where the line to the parents starts. */
	public final Point getPaintingExitPoint(){
		//only one of the two is shown (the missing one is not drawn): the line starts from the box that is there, not from a group connector
		final boolean fatherShown = fatherPanel.isVisible();
		final boolean motherShown = motherPanel.isVisible();
		if(fatherShown != motherShown){
			final IndividualPanel shown = (fatherShown? fatherPanel: motherPanel);
			if(treeLayout == TreeLayout.VERTICAL){
				final Point p = SwingUtilities.convertPoint(shown, shown.getPaintingVerticalEnterPoint(), this);
				return new Point(p.x, getHeight() - 1);
			}

			final Point p = SwingUtilities.convertPoint(shown, shown.getPaintingHorizontalEnterPoint(), this);
			return new Point(0, p.y);
		}

		if(treeLayout == TreeLayout.VERTICAL){
			Point p1 = fatherPanel.getPaintingVerticalEnterPoint();
			p1 = SwingUtilities.convertPoint(fatherPanel, p1, this);
			Point p2 = motherPanel.getPaintingVerticalEnterPoint();
			p2 = SwingUtilities.convertPoint(motherPanel, p2, this);
			return new Point((p1.x + p2.x) / 2, getHeight() - GROUP_EXITING_HEIGHT - 1);
		}

		Point p1 = fatherPanel.getPaintingHorizontalEnterPoint();
		p1 = SwingUtilities.convertPoint(fatherPanel, p1, this);
		Point p2 = motherPanel.getPaintingHorizontalEnterPoint();
		p2 = SwingUtilities.convertPoint(motherPanel, p2, this);
		return new Point(GROUP_EXITING_HEIGHT, (p1.y + p2.y - 1) / 2);
	}


	public Side getSideOf(final IndividualPanel panel){
		if(panel == fatherPanel)
			return Side.LEFT;
		if(panel == motherPanel)
			return Side.RIGHT;
		return null;
	}

	public boolean isEmpty(){
		return (father == null && mother == null);
	}

	@Override
	public String toString(){
		return (father != null? father.getId(): "<null>")
			+ "+"
			+ (mother != null? mother.getId(): "<null>");
	}


	public static void main(final String[] args) throws IOException{
		try{
			UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
		}
		catch(final Exception ignored){}

		String modelUri = "/tests/TGMZ.flef";
		String recordId = "I1";

		final String content;
		try(final InputStream is = PartnersPanel.class.getResourceAsStream(modelUri)){
			content = new String(is.readAllBytes(), StandardCharsets.UTF_8);
		}

		final FLEFParser parser = new FLEFParser();
		final FLEFModel model = parser.parse(content);


		EventQueue.invokeLater(() -> {
			final PartnersPanel panel = PartnersPanel.create(BoxPanelType.PRIMARY, TreeLayout.VERTICAL, model,
				null);
//			panel.withBiologicalParents(recordId);
//			panel.setGroupListener(groupListener);
//			panel.setPersonListener(personListener);

			final JFrame frame = new JFrame();
			frame.setLayout(new BorderLayout());
			frame.add(panel, BorderLayout.NORTH);
			frame.pack();
			frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
			frame.setLocationRelativeTo(null);
			frame.setVisible(true);
		});
	}

}
