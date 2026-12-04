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

import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import java.util.List;


/**
 * An editor that is cancelled asks before throwing away a change: the change is seen in what its components hold.
 */
class DialogChangeGuardTest{

	@Test
	void whatTheComponentsHoldChangesTheState(){
		final JPanel panel = new JPanel();
		final JTextField text = new JTextField("a");
		final JCheckBox check = new JCheckBox();
		final JComboBox<String> combo = new JComboBox<>(new String[]{"x", "y"});
		final JSpinner spinner = new JSpinner();
		panel.add(text);
		panel.add(check);
		panel.add(combo);
		panel.add(spinner);

		final List<Object> initial = DialogChangeGuard.stateOf(panel, () -> null);
		Assertions.assertEquals(initial, DialogChangeGuard.stateOf(panel, () -> null));

		text.setText("b");
		Assertions.assertNotEquals(initial, DialogChangeGuard.stateOf(panel, () -> null));
		text.setText("a");
		Assertions.assertEquals(initial, DialogChangeGuard.stateOf(panel, () -> null));

		check.setSelected(true);
		Assertions.assertNotEquals(initial, DialogChangeGuard.stateOf(panel, () -> null));
		check.setSelected(false);

		combo.setSelectedIndex(1);
		Assertions.assertNotEquals(initial, DialogChangeGuard.stateOf(panel, () -> null));
		combo.setSelectedIndex(0);

		spinner.setValue(3);
		Assertions.assertNotEquals(initial, DialogChangeGuard.stateOf(panel, () -> null));
		spinner.setValue(0);
		Assertions.assertEquals(initial, DialogChangeGuard.stateOf(panel, () -> null));
	}

	@Test
	void theExtraStateCounts(){
		final JPanel panel = new JPanel();
		final int[] extra = {1};

		final List<Object> initial = DialogChangeGuard.stateOf(panel, () -> extra[0]);
		extra[0] = 2;

		Assertions.assertNotEquals(initial, DialogChangeGuard.stateOf(panel, () -> extra[0]));
	}

}
