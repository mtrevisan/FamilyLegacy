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
package io.github.mtrevisan.familylegacy.ui.components.dates;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateReader;
import io.github.mtrevisan.familylegacy.io.model.readers.date.DateShorthand;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecordHelper;
import io.github.mtrevisan.familylegacy.ui.helpers.MessageDialogs;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.border.TitledBorder;
import java.awt.Window;


/**
 * Panel for {@code SPANNING} date (duration) according to FLEF 0.2.0.
 * <p>
 * Structure:
 * <pre>
 * struct SpanningDate {
 *   from?: SingleDate
 *   to?: SingleDate
 *
 *   require one_of(from, to)
 * }
 * </pre>
 */
public class SpanningDatePanel extends JPanel{

	private final SingleDatePanel fromPanel;
	private final SingleDatePanel toPanel;


	public SpanningDatePanel(final Window parent, final FLEFModel model){
		this.fromPanel = new SingleDatePanel(parent, model);
		this.toPanel = new SingleDatePanel(parent, model);


		initComponents();
	}


	private void initComponents(){
		setLayout(new MigLayout("ins 0,fillx,top", "[grow,fill][grow,fill]"));
		setBorder(BorderFactory.createEmptyBorder(5, 0, 5, 0));

		final JPanel fromPanel = new JPanel(new MigLayout("fillx", "[trailing]rel[grow]"));
		fromPanel.setBorder(new TitledBorder(I18N.t("dialog.date.spanning_from")));
		fromPanel.add(this.fromPanel, "growx");
		add(fromPanel, "growx");

		final JPanel toPanel = new JPanel(new MigLayout("fillx", "[trailing]rel[grow]"));
		toPanel.setBorder(new TitledBorder(I18N.t("dialog.date.spanning_to")));
		toPanel.add(this.toPanel, "growx");
		add(toPanel, "growx");
	}

	public void load(final FLEFRecord record){
		clear();

		if(record == null || record.isEmpty())
			return;

		final FLEFRecord from = FLEFRecordHelper.findChild(record, DateReader.TAG_FROM);
		if(from != null)
			fromPanel.load(from);

		final FLEFRecord to = FLEFRecordHelper.findChild(record, DateReader.TAG_TO);
		if(to != null)
			toPanel.load(to);
	}

	public FLEFRecord saveToRecord(){
		final FLEFRecord record = FLEFRecord.createEmpty();

		if(fromPanel.hasData()){
			final FLEFRecord from = fromPanel.save();
			record.addChildWithTag(DateReader.TAG_FROM, from);
		}

		if(toPanel.hasData()){
			final FLEFRecord to = toPanel.save();
			record.addChildWithTag(DateReader.TAG_TO, to);
		}

		return (record.hasData()? record.setTag(DateReader.TAG_SPANNING): FLEFRecord.createEmpty());
	}

	/**
	 * Replaces the content with dates typed in the short notation: used by the quick entry.
	 *
	 * @param from	the beginning, or {@code null}
	 * @param to	the end, or {@code null}
	 * @param calendarCode	the code of the calendar of the dates, {@code null} for the default one
	 */
	public void setShorthand(final DateShorthand.Single from, final DateShorthand.Single to, final String calendarCode){
		fromPanel.setShorthand(from, calendarCode);
		toPanel.setShorthand(to, calendarCode);
	}

	/** @return	The code of the calendar of the dates (the one of the end that has a date, the beginning first). */
	public String getCalendar(){
		return (fromPanel.hasData() || !toPanel.hasData()? fromPanel.getCalendar(): toPanel.getCalendar());
	}

	public void clear(){
		fromPanel.clear();
		toPanel.clear();
	}

	public boolean hasData(){
		return (fromPanel.hasData() || toPanel.hasData());
	}

	public boolean validateData(){
		if(!hasData()){
			MessageDialogs.show(this,
				I18N.tf("validation.at_least_one_of", I18N.t("dialog.date.spanning_from"), I18N.t("dialog.date.spanning_to")),
				I18N.t("validation.title"), JOptionPane.ERROR_MESSAGE);

			return false;
		}

		if(fromPanel.hasData() && !fromPanel.validateData())
			return false;

		if(toPanel.hasData() && !toPanel.validateData())
			return false;

		//FROM <= TO
		return SingleDatePanel.validateOrder(this, fromPanel, toPanel, "dialog.date.spanning_from", "dialog.date.spanning_to");
	}

}
