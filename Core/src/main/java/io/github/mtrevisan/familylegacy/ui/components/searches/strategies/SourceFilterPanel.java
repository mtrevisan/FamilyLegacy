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
package io.github.mtrevisan.familylegacy.ui.components.searches.strategies;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.model.readers.SourceReader;
import io.github.mtrevisan.familylegacy.search.SearchCriteria;
import io.github.mtrevisan.familylegacy.ui.bindings.ComboBoxSearch;
import io.github.mtrevisan.familylegacy.ui.components.searches.RecordFilterPanel;
import io.github.mtrevisan.familylegacy.ui.helpers.GUIHelper;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.event.DocumentListener;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;


/**
 * Filter panel for Source records: title, author, publisher, media type, and place.
 */
public class SourceFilterPanel extends JPanel implements RecordFilterPanel{

	private final JTextField titleField = new JTextField(20);
	private final JTextField authorField = new JTextField(20);
	private final JTextField publisherField = new JTextField(20);
	private final JComboBox<String> kindCombo = ComboBoxSearch.localized(new JComboBox<>(GUIHelper.fillCombo(SourceReader.KINDS, I18N.t("search.combo.any"))), "enum.source.kind");
	private final JComboBox<String> mediaTypeCombo = ComboBoxSearch.localized(new JComboBox<>(GUIHelper.fillCombo(SourceReader.MEDIA_TYPES, I18N.t("search.combo.any"))), "enum.source.media_type");
	private final JTextField placeField = new JTextField(20);

	private final Consumer<SearchCriteria> onChanged;


	public SourceFilterPanel(final Consumer<SearchCriteria> onChanged){
		this.onChanged = onChanged;

		initComponents();

		setupListeners();
	}


	private void initComponents(){
		setLayout(new MigLayout("wrap 2,gap 5", "[][grow,fill]", "[]"));
		setBorder(BorderFactory.createTitledBorder(I18N.tf("dialog.search_filter.title", I18N.t("dialog.component.sources"))));

		add(GUIHelper.labelFor(I18N.l("dialog.source.title"), titleField));
		add(titleField, "growx");
		add(GUIHelper.labelFor(I18N.l("dialog.source.author"), authorField));
		add(authorField, "growx");
		add(GUIHelper.labelFor(I18N.l("dialog.source.publisher"), publisherField));
		add(publisherField, "growx");
		add(GUIHelper.labelFor(I18N.l("dialog.source.kind"), kindCombo));
		add(kindCombo, "growx");
		add(GUIHelper.labelFor(I18N.l("dialog.source.media_type"), mediaTypeCombo));
		add(mediaTypeCombo, "growx");
		add(GUIHelper.labelFor(I18N.l("dialog.place"), placeField));
		add(placeField, "growx");
	}

	private void setupListeners(){
		kindCombo.addActionListener(e -> fireChanged());
		mediaTypeCombo.addActionListener(e -> fireChanged());

		final DocumentListener docListener = new DocumentChangeListener(this::fireChanged);

		titleField.getDocument()
			.addDocumentListener(docListener);
		authorField.getDocument()
			.addDocumentListener(docListener);
		publisherField.getDocument()
			.addDocumentListener(docListener);
		placeField.getDocument()
			.addDocumentListener(docListener);
	}

	private void fireChanged(){
		if(onChanged != null)
			onChanged.accept(null);
	}

	@Override
	public Map<String, String> getFilters(){
		final Map<String, String> filters = new HashMap<>();
		filters.put(SourceReader.TAG_TITLE, getTitle());
		filters.put(SourceReader.TAG_AUTHOR, getAuthor());
		filters.put(SourceReader.TAG_PUBLISHER, getPublisher());
		filters.put(SourceReader.TAG_KIND, getKind());
		filters.put(SourceReader.TAG_MEDIA_TYPE, getMediaType());
		filters.put(SourceReader.TAG_PLACE, getPlace());
		return filters;
	}

	public String getTitle(){
		return titleField.getText().trim();
	}

	public String getAuthor(){
		return authorField.getText().trim();
	}

	public String getPublisher(){
		return publisherField.getText().trim();
	}

	public String getKind(){
		return (kindCombo.getSelectedIndex() == 0? null: (String)kindCombo.getSelectedItem());
	}

	public String getMediaType(){
		return (mediaTypeCombo.getSelectedIndex() == 0? null: (String)mediaTypeCombo.getSelectedItem());
	}

	public String getPlace(){
		return placeField.getText().trim();
	}

}
