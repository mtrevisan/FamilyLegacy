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
package io.github.mtrevisan.familylegacy.ui.helpers;

import io.github.mtrevisan.calendars.assistant.CalendarConversionTool;
import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.quickentry.DateShorthandChecker;
import org.apache.commons.lang3.StringUtils;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;
import java.awt.Color;
import java.awt.Container;
import java.beans.PropertyChangeListener;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;


/**
 * A line to put under a date field: it tells, while the date is typed, that its calendar does not recognize it (in red), or that it
 * can be read in more than one way, or that an Islamic year is outside the official table (in grey).
 * <p>
 * The line follows the field, and the calendar if it is given a combo to listen to; it never stops the user.
 * </p>
 */
public class DateFieldMessage extends JLabel{

	private final JTextComponent dateField;
	private final Supplier<String> calendar;
	private final boolean hideWhenBlank;


	/**
	 * @param dateField	The field the date is typed in.
	 * @param calendar	Gives the code of the calendar of the date (it is asked each time the date is checked).
	 * @param hideWhenBlank	Whether the line disappears when there is nothing to say (otherwise it stays, blank, to keep the height of
	 * 	the layout).
	 */
	public DateFieldMessage(final JTextComponent dateField, final Supplier<String> calendar, final boolean hideWhenBlank){
		super(StringUtils.SPACE);

		this.dateField = dateField;
		this.calendar = calendar;
		this.hideWhenBlank = hideWhenBlank;

		dateField.getDocument()
			.addDocumentListener(new DocumentListener(){
				@Override
				public void insertUpdate(final DocumentEvent e){
					refresh();
				}

				@Override
				public void removeUpdate(final DocumentEvent e){
					refresh();
				}

				@Override
				public void changedUpdate(final DocumentEvent e){
					refresh();
				}
			});

		refresh();
	}


	/**
	 * Makes the line follow a combo of calendars too.
	 *
	 * @param calendarCombo	The combo that holds the calendar (its selection and, if editable, its text).
	 * @return	This line.
	 */
	public DateFieldMessage followCalendar(final JComboBox<?> calendarCombo){
		calendarCombo.addItemListener(e -> refresh());
		if(calendarCombo.getEditor().getEditorComponent() instanceof JTextComponent editor)
			editor.getDocument()
				.addDocumentListener(new DocumentListener(){
					@Override
					public void insertUpdate(final DocumentEvent e){
						refresh();
					}

					@Override
					public void removeUpdate(final DocumentEvent e){
						refresh();
					}

					@Override
					public void changedUpdate(final DocumentEvent e){
						refresh();
					}
				});
		return this;
	}

	/**
	 * Keeps the combo of the calendar disabled while there is no date to apply it to.
	 *
	 * @param calendarCombo	The combo that holds the calendar.
	 * @param hasDate	Tells whether there is a date (and the calendar can be chosen).
	 * @param dateFields	The fields the date is typed in: the combo is updated when their text changes or they are enabled/disabled.
	 * @return	What to run to update the combo, when something else than the fields changes.
	 */
	public static Runnable enableCalendarWithDate(final JComboBox<?> calendarCombo, final BooleanSupplier hasDate,
			final JTextComponent... dateFields){
		final Runnable update = () -> calendarCombo.setEnabled(hasDate.getAsBoolean());
		final DocumentListener documentListener = new DocumentListener(){
			@Override
			public void insertUpdate(final DocumentEvent e){
				update.run();
			}

			@Override
			public void removeUpdate(final DocumentEvent e){
				update.run();
			}

			@Override
			public void changedUpdate(final DocumentEvent e){
				update.run();
			}
		};
		final PropertyChangeListener enabledListener = e -> update.run();
		for(final JTextComponent field : dateFields){
			field.getDocument()
				.addDocumentListener(documentListener);
			field.addPropertyChangeListener("enabled", enabledListener);
		}
		update.run();
		return update;
	}

	/** Checks the date again. */
	public void refresh(){
		final String date = dateField.getText();
		final String calendarCode = StringUtils.strip(calendar.get());
		DateShorthandChecker.Problem problem = null;
		if(StringUtils.isNotBlank(date) && StringUtils.isNotBlank(calendarCode))
			problem = DateShorthandChecker.check(date.strip(), calendarCode, Locale.getDefault());

		if(problem == null){
			final int islamicYear = (StringUtils.isNotBlank(date) && StringUtils.isNotBlank(calendarCode)?
				CalendarConversionTool.approximateIslamicYear(calendarCode, date.strip()): 0);
			if(islamicYear != 0)
				show(I18N.tf("dialog.date.islamic_approximate", islamicYear), UIManager.getColor("Label.disabledForeground"), true);
			else
				show(StringUtils.SPACE, null, false);
		}
		else if(problem.kind() == DateShorthandChecker.Kind.AMBIGUOUS)
			show(I18N.tf("dialog.quick_entry.date.ambiguous", problem.date()), UIManager.getColor("Label.disabledForeground"), true);
		else{
			show(I18N.tf("dialog.quick_entry.date.not_valid", problem.date(), I18N.t("enum.date.calendar." + calendarCode, calendarCode)),
				ThemeColors.error(), true);
		}
	}

	private void show(final String text, final Color color, final boolean visible){
		setText(text);
		if(color != null)
			setForeground(color);

		if(hideWhenBlank && isVisible() != visible){
			setVisible(visible);

			final Container parent = getParent();
			if(parent != null){
				parent.revalidate();
				parent.repaint();
			}
		}
	}

}
