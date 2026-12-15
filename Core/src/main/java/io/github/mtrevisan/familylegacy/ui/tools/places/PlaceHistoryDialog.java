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
package io.github.mtrevisan.familylegacy.ui.tools.places;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.RecordDisplay;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.temporal.PlaceHistory;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.RowTableModel;
import io.github.mtrevisan.familylegacy.ui.components.projections.actions.ToolDialogs;
import io.github.mtrevisan.familylegacy.ui.components.searches.service.RecordSelectionDialog;
import io.github.mtrevisan.familylegacy.ui.handlers.PlaceHandler;
import io.github.mtrevisan.familylegacy.ui.helpers.BackgroundTask;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.HintTextField;
import io.github.mtrevisan.familylegacy.ui.helpers.PickMenu;
import org.apache.commons.lang3.StringUtils;

import javax.swing.BorderFactory;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;


/**
 * The history of a place seen from the place itself (see {@link PlaceHistory}): the chronology of what happened there, who was there, and
 * which places contained it in each period.
 * <p>
 * The place is picked with the right button of the mouse on its field. A double-click on a row opens the record (for a period of the
 * jurisdictions, the place that contained it); the lists are read again afterwards. Nothing here changes the file by itself.
 */
final class PlaceHistoryDialog extends JDialog{

	private final FLEFModel model;

	private final HintTextField placeField = new HintTextField(StringUtils.EMPTY, 28);
	private final JCheckBox insideBox = new JCheckBox(I18N.t("dialog.place_history.inside"), true);
	private final JLabel summary = new JLabel(StringUtils.SPACE);
	private final Map<PlaceHistory.Kind, JCheckBox> kindBoxes = new EnumMap<>(PlaceHistory.Kind.class);
	private final JComboBox<String> erasKind = new JComboBox<>();
	private final JTable chronologyTable;
	private final JTable residentsTable;
	private final JTable erasTable;

	private final List<PlaceHistory.Item> shownItems = new ArrayList<>();
	private final List<FLEFRecord> residentRecords = new ArrayList<>();
	private final List<PlaceHistory.Era> shownEras = new ArrayList<>();

	private String placeId;
	private PlaceHistory.Result result = PlaceHistory.Result.empty();
	private boolean loading;


	/**
	 * @param owner	The parent window; may be {@code null}.
	 * @param model	The model.
	 * @param placeId	The place to start from, {@code null} (or not a place) for none.
	 */
	PlaceHistoryDialog(final Window owner, final FLEFModel model, final String placeId){
		super(owner, I18N.t("dialog.place_history.title"), ModalityType.APPLICATION_MODAL);

		ToolDialogs.installEscapeToClose(this);

		this.model = model;
		this.placeId = (PlaceHandler.isOfType(placeId != null? model.getRecordById(placeId): null)? placeId: null);

		chronologyTable = ToolDialogs.createTable(new RowTableModel(chronologyColumns(), List.of()), this::openItem);
		residentsTable = ToolDialogs.createTable(new RowTableModel(residentsColumns(), List.of()), this::openResident);
		erasTable = ToolDialogs.createTable(new RowTableModel(erasColumns(), List.of()), this::openEra);

		final JTabbedPane tabs = new JTabbedPane();
		GUIHelper.addTab(tabs, I18N.t("tab.title.place_history_chronology"), "place_history_chronology", createChronologyTab());
		GUIHelper.addTab(tabs, I18N.t("tab.title.place_history_residents"), "place_history_residents",
			new JScrollPane(residentsTable));
		GUIHelper.addTab(tabs, I18N.t("tab.title.place_history_eras"), "place_history_eras", createErasTab());

		final JPanel header = new JPanel(new BorderLayout());
		header.add(createTop(), BorderLayout.NORTH);
		summary.setBorder(BorderFactory.createEmptyBorder(2, 10, 4, 10));
		header.add(summary, BorderLayout.SOUTH);

		setLayout(new BorderLayout(6, 6));
		add(header, BorderLayout.NORTH);
		add(tabs, BorderLayout.CENTER);
		setPreferredSize(new Dimension(1040, 680));

		insideBox.addActionListener(e -> reload());
		erasKind.addActionListener(e -> {
			if(!loading)
				fillEras();
		});
		reload();

		pack();
		setLocationRelativeTo(owner);
	}


	private JPanel createTop(){
		final JPanel top = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 4));
		top.add(GUIHelper.labelFor(I18N.l("dialog.place_history.place"), placeField));
		placeField.setEditable(false);
		placeField.setToolTipText(I18N.t("tooltip.pick.place"));
		PickMenu.install(placeField, () -> {
			final FLEFRecord chosen = choosePlace();
			if(chosen != null){
				placeId = chosen.getId();
				reload();
			}
		}, null);
		top.add(placeField);

		GUIHelper.withTooltip(insideBox, "dialog.place_history.inside.tooltip");
		top.add(insideBox);
		return top;
	}

	private JPanel createChronologyTab(){
		final JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 2));
		for(final PlaceHistory.Kind kind : PlaceHistory.Kind.values()){
			final JCheckBox box = new JCheckBox(kindLabel(kind), true);
			box.addActionListener(e -> fillChronology());
			kindBoxes.put(kind, box);
			filters.add(box);
		}

		final JPanel panel = new JPanel(new BorderLayout());
		panel.add(filters, BorderLayout.NORTH);
		panel.add(new JScrollPane(chronologyTable), BorderLayout.CENTER);
		return panel;
	}

	private JPanel createErasTab(){
		final JPanel top = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 2));
		top.add(GUIHelper.labelFor(I18N.l("dialog.place_history.eras.kind"), erasKind));
		top.add(erasKind);

		final JPanel panel = new JPanel(new BorderLayout());
		panel.add(top, BorderLayout.NORTH);
		panel.add(new JScrollPane(erasTable), BorderLayout.CENTER);
		return panel;
	}

	private static String[] chronologyColumns(){
		return new String[]{I18N.t("column.date"), I18N.t("column.kind"), I18N.t("column.place_history.what"),
			I18N.t("column.place_history.detail"), I18N.t("column.place"), I18N.t("column.place_history.people")};
	}

	private static String[] residentsColumns(){
		return new String[]{I18N.t("column.individual"), I18N.t("column.place_history.from"), I18N.t("column.place_history.to"),
			I18N.t("column.place_history.facts"), I18N.t("column.place_history.what")};
	}

	private static String[] erasColumns(){
		return new String[]{I18N.t("column.place_history.from"), I18N.t("column.place_history.to"),
			I18N.t("column.place_history.containers")};
	}

	static String kindLabel(final PlaceHistory.Kind kind){
		return I18N.t("text.place_history.kind." + kind.name().toLowerCase(Locale.ROOT));
	}

	@SuppressWarnings("unchecked")
	private FLEFRecord choosePlace(){
		final FLEFRecord[] chosen = new FLEFRecord[1];
		final RecordSelectionDialog dialog = RecordSelectionDialog.create(this, model, (record, handler) -> chosen[0] = record,
			PlaceHandler.class);
		dialog.setVisible(true);
		return (dialog.isConfirmed()? chosen[0]: null);
	}


	/** Reads the model again and fills the lists. */
	private void reload(){
		loading = true;
		try{
			final String id = placeId;
			final boolean inside = insideBox.isSelected();
			result = (id != null? BackgroundTask.compute(this, () -> PlaceHistory.build(model, id, inside)): PlaceHistory.Result.empty());
			final FLEFRecord place = result.place();
			placeField.setText(place != null? RecordDisplay.describe(place, model): StringUtils.EMPTY);

			final String previousKind = (String)erasKind.getSelectedItem();
			erasKind.removeAllItems();
			for(final String kind : result.kinds())
				erasKind.addItem(kind);
			if(previousKind != null && result.kinds().contains(previousKind))
				erasKind.setSelectedItem(previousKind);
		}
		finally{
			loading = false;
		}

		summary.setText(summaryText());
		fillChronology();
		fillResidents();
		fillEras();
	}

	String summaryText(){
		if(result.isEmpty())
			return I18N.t(placeId == null? "text.place_history.hint": "text.place_history.not_found");

		final long dated = result.items().stream()
			.filter(PlaceHistory.Item::isDated)
			.count();
		final String text = I18N.tf("text.place_history.summary", result.items().size(), dated, result.residents().size(),
			result.kinds().size());
		return (result.insidePlaces() > 0? text + StringUtils.SPACE + I18N.tf("text.place_history.summary.inside", result.insidePlaces()): text);
	}

	private void fillChronology(){
		shownItems.clear();
		final List<Object[]> rows = new ArrayList<>();
		for(final PlaceHistory.Item item : result.items()){
			if(!kindBoxes.get(item.kind()).isSelected())
				continue;

			shownItems.add(item);
			rows.add(new Object[]{item.date(), kindLabel(item.kind()), item.label(), item.detail(), item.place(), item.people()});
		}
		RowTableModel.replaceModel(chronologyTable, new RowTableModel(chronologyColumns(), rows));
		final int[] widths = {110, 120, 220, 260, 200, 240};
		for(int i = 0; i < widths.length; i ++)
			chronologyTable.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
	}

	private void fillResidents(){
		residentRecords.clear();
		final List<Object[]> rows = new ArrayList<>();
		for(final PlaceHistory.Resident resident : result.residents()){
			residentRecords.add(resident.individual());
			rows.add(new Object[]{resident.name(), resident.from(), resident.to(), resident.facts(), resident.what()});
		}
		RowTableModel.replaceModel(residentsTable, new RowTableModel(residentsColumns(), rows));
		final int[] widths = {260, 110, 110, 60, 420};
		for(int i = 0; i < widths.length; i ++)
			residentsTable.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
	}

	private void fillEras(){
		shownEras.clear();
		final List<Object[]> rows = new ArrayList<>();
		final String kind = (String)erasKind.getSelectedItem();
		final List<PlaceHistory.Era> eras = (kind != null? result.eras().get(kind): null);
		if(eras != null)
			for(final PlaceHistory.Era era : eras){
				shownEras.add(era);
				rows.add(new Object[]{era.from(), era.to(), chainText(era)});
			}
		RowTableModel.replaceModel(erasTable, new RowTableModel(erasColumns(), rows));
		final int[] widths = {140, 140, 700};
		for(int i = 0; i < widths.length; i ++)
			erasTable.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
	}

	String chainText(final PlaceHistory.Era era){
		if(era.containers().isEmpty())
			return I18N.t("text.place_history.no_container");

		final List<String> names = new ArrayList<>(era.containers().size());
		for(final FLEFRecord container : era.containers())
			names.add(RecordDisplay.describe(container, model));
		return String.join(" → ", names);
	}


	/* ======================================================================
	 *                          Opening
	 * ====================================================================== */

	private void openItem(final int row){
		if(row >= 0 && row < shownItems.size())
			edit(shownItems.get(row).record());
	}

	private void openResident(final int row){
		if(row >= 0 && row < residentRecords.size())
			edit(residentRecords.get(row));
	}

	private void openEra(final int row){
		if(row >= 0 && row < shownEras.size())
			edit(shownEras.get(row).nearest());
	}

	private void edit(final FLEFRecord record){
		if(record == null)
			return;

		ToolDialogs.openRecordEditor(this, model, record);

		reload();
	}


	/* ======================================================================
	 *                          For the tests
	 * ====================================================================== */

	PlaceHistory.Result result(){
		return result;
	}

	JTable chronologyTable(){
		return chronologyTable;
	}

	JTable residentsTable(){
		return residentsTable;
	}

	JTable erasTable(){
		return erasTable;
	}

	JComboBox<String> erasKind(){
		return erasKind;
	}

	JCheckBox insideBox(){
		return insideBox;
	}

	JCheckBox kindBox(final PlaceHistory.Kind kind){
		return kindBoxes.get(kind);
	}

	String summaryLabelText(){
		return summary.getText();
	}

}
