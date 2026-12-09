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
package io.github.mtrevisan.familylegacy.ui.tools.files.importation;

import io.github.mtrevisan.familylegacy.i18n.I18N;
import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.merger.FileJoin;
import io.github.mtrevisan.familylegacy.io.merger.manual.MergeGrammar;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JRadioButton;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;


/** The dialog that shows what adding a file would do: the numbers, the branches that join nothing, and the choices. */
class JoinPreviewDialogTest{

	private static final String HEADER = """
		header {
			protocol {
				name Family LEgacy Format
				version 0.2.0
			}
			date 2026-01-01T00:00:00Z
		}
		""";

	private static String person(final String id, final String given, final String family){
		return "individual " + id + " {\n\tname {\n\t\tpart {\n\t\t\ttype given\n\t\t\tvalue " + given + "\n\t\t}\n"
			+ "\t\tpart {\n\t\t\ttype family\n\t\t\tvalue " + family + "\n\t\t}\n\t}\n\tsex male\n\taudit.creation.date 2020-01-01T00:00:00Z\n}\n";
	}

	private static <T extends Component> List<T> all(final Container container, final Class<T> type){
		final List<T> found = new ArrayList<>();
		for(final Component child : container.getComponents()){
			if(type.isInstance(child))
				found.add(type.cast(child));
			if(child instanceof Container nested)
				found.addAll(all(nested, type));
		}
		return found;
	}


	@Test
	void theDialogTellsTheBranchesThatJoinNobodyAndTheChoicesAreReturned() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless());
		Assumptions.assumeTrue(MergeGrammar.instance() != null);

		final FLEFModel open = new FLEFParser().parse(HEADER + person("I1", "Anna", "Verdi"));
		final FLEFModel incoming = new FLEFParser().parse(HEADER + person("I1", "Carlo", "Neri"));
		final FileJoin.Preview preview = FileJoin.preview(MergeGrammar.instance(), open, incoming, FileJoin.Mode.UNITE_CERTAIN, Clock.systemUTC());

		final JoinPreviewDialog[] dialog = new JoinPreviewDialog[1];
		SwingUtilities.invokeAndWait(() -> {
			dialog[0] = new JoinPreviewDialog(null, "cousin.flef", preview.report().mergedModel(), preview, FileJoin.Mode.UNITE_CERTAIN,
				"Imported on 2026-12-09", 0);
			dialog[0].setModalityType(java.awt.Dialog.ModalityType.MODELESS);
			dialog[0].setVisible(true);
		});
		try{
			SwingUtilities.invokeAndWait(() -> {
				final List<String> texts = all(dialog[0], JLabel.class).stream()
					.map(JLabel::getText)
					.toList();
				//nobody in common: the other file does not join, and its branch is told by its oldest person
				Assertions.assertTrue(texts.stream().anyMatch(text -> text.contains(I18N.t("dialog.join.joins.none"))), texts.toString());
				final List<JTable> tables = all(dialog[0], JTable.class);
				boolean branchListed = false;
				for(final JTable table : tables)
					for(int row = 0; row < table.getRowCount(); row ++)
						branchListed |= "Carlo Neri".equals(table.getValueAt(row, 1));
				Assertions.assertTrue(branchListed);

				//the branch is added unless the user unticks it
				Assertions.assertTrue(dialog[0].selection().leftOutBranches().isEmpty());
				for(final JTable table : tables)
					if(table.getRowCount() > 0 && table.getValueAt(0, 0) instanceof Boolean)
						table.getModel().setValueAt(Boolean.FALSE, 0, 0);
				Assertions.assertEquals(1, dialog[0].selection().leftOutBranches().size());

				//the other way of uniting asks for a new comparison
				final JRadioButton propose = all(dialog[0], JRadioButton.class).get(2);
				propose.doClick();
				Assertions.assertEquals(JoinPreviewDialog.Choice.AGAIN, dialog[0].choice());
				Assertions.assertEquals(FileJoin.Mode.PROPOSE_ONLY, dialog[0].selectedMode());
			});

			SwingUtilities.invokeAndWait(() -> {
				dialog[0] = new JoinPreviewDialog(null, "cousin.flef", preview.report().mergedModel(), preview, FileJoin.Mode.UNITE_CERTAIN,
					"Imported on 2026-12-09", 0);
				dialog[0].setModalityType(java.awt.Dialog.ModalityType.MODELESS);
				dialog[0].setVisible(true);
				Assertions.assertEquals(JoinPreviewDialog.Choice.CANCEL, dialog[0].choice());
				final JButton add = all(dialog[0], JButton.class).stream()
					.filter(button -> I18N.t("dialog.join.add").equals(button.getText()))
					.findFirst()
					.orElseThrow();
				add.doClick();
				Assertions.assertEquals(JoinPreviewDialog.Choice.ADD, dialog[0].choice());
				Assertions.assertTrue(dialog[0].tagNewPeople());
			});
		}
		finally{
			SwingUtilities.invokeAndWait(() -> dialog[0].dispose());
		}
	}

}
