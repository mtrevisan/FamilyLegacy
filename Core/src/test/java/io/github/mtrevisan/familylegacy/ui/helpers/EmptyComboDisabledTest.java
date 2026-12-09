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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;


/** A read-only combo box with nothing to choose is disabled, and enabled again when it has something. */
class EmptyComboDisabledTest{

	@Test
	void anEmptyComboIsDisabled(){
		final JComboBox<String> combo = new JComboBox<>(new String[0]);
		EmptyComboDisabled.attach(combo);

		Assertions.assertFalse(combo.isEnabled());
	}

	@Test
	void aComboWithOnlyANullItemIsDisabled(){
		final JComboBox<String> combo = new JComboBox<>(new String[]{null});
		EmptyComboDisabled.attach(combo);

		Assertions.assertFalse(combo.isEnabled());
	}

	@Test
	void aComboWithAnItemStaysEnabled(){
		final JComboBox<String> combo = new JComboBox<>(new String[]{null, "a"});
		EmptyComboDisabled.attach(combo);

		Assertions.assertTrue(combo.isEnabled());
	}

	@Test
	void itFollowsTheItems(){
		final DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>();
		final JComboBox<String> combo = new JComboBox<>(model);
		EmptyComboDisabled.attach(combo);
		Assertions.assertFalse(combo.isEnabled());

		model.addElement("a");
		Assertions.assertTrue(combo.isEnabled());

		model.removeAllElements();
		Assertions.assertFalse(combo.isEnabled());
	}

	@Test
	void itFollowsAReplacedModel(){
		final JComboBox<String> combo = new JComboBox<>(new String[0]);
		EmptyComboDisabled.attach(combo);

		combo.setModel(new DefaultComboBoxModel<>(new String[]{"a"}));
		Assertions.assertTrue(combo.isEnabled());
	}

	@Test
	void aComboTheProgramDisabledStaysDisabled(){
		final DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>();
		final JComboBox<String> combo = new JComboBox<>(model);
		combo.setEnabled(false);
		EmptyComboDisabled.attach(combo);

		model.addElement("a");
		Assertions.assertFalse(combo.isEnabled());

		combo.setEnabled(true);
		Assertions.assertTrue(combo.isEnabled());
	}

	@Test
	void anEmptyComboIsNotEnabledByTheProgramUntilItHasItems(){
		final DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>();
		final JComboBox<String> combo = new JComboBox<>(model);
		EmptyComboDisabled.attach(combo);

		combo.setEnabled(true);
		Assertions.assertFalse(combo.isEnabled());

		model.addElement("a");
		Assertions.assertTrue(combo.isEnabled());
	}

	@Test
	void anEditableComboIsLeftAlone(){
		final JComboBox<String> combo = new JComboBox<>(new String[0]);
		combo.setEditable(true);
		EmptyComboDisabled.attach(combo);

		Assertions.assertTrue(combo.isEnabled());
	}

}
