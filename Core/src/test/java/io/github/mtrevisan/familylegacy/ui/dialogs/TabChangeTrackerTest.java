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

import io.github.mtrevisan.familylegacy.ui.bindings.BoundComboBox;
import io.github.mtrevisan.familylegacy.ui.components.ImageCarouselPanel;
import org.junit.jupiter.api.Test;

import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.text.JTextComponent;
import java.awt.Component;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;


class TabChangeTrackerTest{

	@Test
	void theImagesShownAreNotAChange(){
		final JTabbedPane tabs = new JTabbedPane();
		final JPanel sources = new JPanel();
		final ImageCarouselPanel carousel = new ImageCarouselPanel();
		sources.add(carousel);
		tabs.addTab("Sources", sources);

		final TabChangeTracker tracker = new TabChangeTracker(tabs);
		tracker.capture();

		//the images are what the selected citation shows, not something the user wrote
		carousel.setImageUris(java.util.List.of("file:///no-such-image.png"));
		assertTrue(tracker.changedTabs().isEmpty());
		carousel.setImageUris(null);
		assertTrue(tracker.changedTabs().isEmpty());
	}

	@Test
	void anyComponentOfATabMarksIt(){
		final JTabbedPane tabs = new JTabbedPane();
		final JPanel first = new JPanel();
		final JTextField text = new JTextField("a");
		first.add(text);
		final JPanel second = new JPanel();
		final BoundComboBox<String> combo = new BoundComboBox<>("REASON", new String[]{"", "living_person", "privacy_law"});
		combo.setI18NPrefix("enum.privacy.reason");
		combo.setEditable(true);
		final JCheckBox check = new JCheckBox();
		second.add(combo);
		second.add(check);
		tabs.addTab("1", first);
		tabs.addTab("2", second);

		final TabChangeTracker tracker = new TabChangeTracker(tabs);
		tracker.capture();
		assertTrue(tracker.changedTabs().isEmpty());

		text.setText("b");
		assertEquals(Set.<Component>of(first), tracker.changedTabs());
		text.setText("a");
		assertTrue(tracker.changedTabs().isEmpty());

		combo.setSelectedItem("privacy_law");
		assertEquals(Set.<Component>of(second), tracker.changedTabs());
		combo.setSelectedItem("");
		assertTrue(tracker.changedTabs().isEmpty());

		check.setSelected(true);
		assertEquals(Set.<Component>of(second), tracker.changedTabs());
	}

	@Test
	void editableComboShowsTheLabelAndKeepsTheCode(){
		final BoundComboBox<String> combo = new BoundComboBox<>("REASON", new String[]{"", "living_person"});
		combo.setI18NPrefix("enum.privacy.reason");
		combo.setEditable(true);

		combo.setSelectedItem("living_person");

		final String shown = ((JTextComponent)combo.getEditor().getEditorComponent()).getText();
		assertTrue(!shown.contains("_"), shown);
		assertEquals("living_person", combo.getEditor().getItem());
		assertEquals("living_person", combo.getText());
	}

}
