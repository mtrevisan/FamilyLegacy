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
package io.github.mtrevisan.familylegacy.ui.components.searches.service;

import io.github.mtrevisan.familylegacy.io.FLEFParser;
import io.github.mtrevisan.familylegacy.io.model.FLEFModel;
import io.github.mtrevisan.familylegacy.io.model.readers.SexType;
import io.github.mtrevisan.familylegacy.io.model.record.FLEFRecord;
import io.github.mtrevisan.familylegacy.search.query.QueryEdit;
import io.github.mtrevisan.familylegacy.search.query.QueryNode;
import io.github.mtrevisan.familylegacy.search.query.SavedSearchStore;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import javax.swing.tree.DefaultMutableTreeNode;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;


/** The search dialog shows the conditions as a tree, lists the individuals that hold them, and uses the saved searches. */
class AdvancedSearchDialogTest{

	private static final String FLEF = """
		header {
			protocol {
				name Family LEgacy Format
				version 0.2.0
			}
			date 2026-01-01T00:00:00Z
		}
		individual I1 {
			name.part {
				type given
				value Anna
			}
			sex female
		}
		individual I2 {
			name.part {
				type given
				value Bruno
			}
			sex male
		}
		individual I3 {
			name.part {
				type given
				value Carlo
			}
			sex male
		}
		""";


	private static <T> T onEdt(final Function<Void, T> action) throws Exception{
		final List<T> result = new ArrayList<>(1);
		SwingUtilities.invokeAndWait(() -> result.add(action.apply(null)));
		return result.getFirst();
	}

	private static AdvancedSearchDialog dialog(final FLEFModel model, final SavedSearchStore store, final Consumer<FLEFRecord> show)
			throws Exception{
		return onEdt(ignored -> new AdvancedSearchDialog(null, model, store, show));
	}


	@Test
	void aSearchIsShownAsATreeAndItsIndividualsAreListed() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The window needs a display");
		final FLEFModel model = new FLEFParser().parse(FLEF);
		final AdvancedSearchDialog dialog = dialog(model, new SavedSearchStore(null), record -> {});

		SwingUtilities.invokeAndWait(() -> {
			Assertions.assertEquals(1, dialog.tree.getRowCount(), "an empty search is only the group that asks nothing");
			dialog.load(new QueryNode.Group(QueryNode.Operator.AND, List.of(new QueryNode.Sex(SexType.MALE),
				new QueryNode.Not(new QueryNode.Name("carlo")))));

			Assertions.assertEquals(4, dialog.tree.getRowCount(), "the group, the sex, the negation and what it negates");
			Assertions.assertEquals(List.of("I2"), dialog.found().stream().map(FLEFRecord::getId).toList());
			final DefaultMutableTreeNode root = (DefaultMutableTreeNode)dialog.tree.getModel().getRoot();
			Assertions.assertEquals(2, root.getChildCount());
			Assertions.assertEquals(1, root.getChildAt(1).getChildCount(), "a negation has the condition it negates under it");
		});
	}

	@Test
	void theButtonsBuildTheSearchAndOnlyOfferWhatAppliesToTheSelection() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The window needs a display");
		final AdvancedSearchDialog dialog = dialog(new FLEFParser().parse(FLEF), new SavedSearchStore(null), record -> {});

		SwingUtilities.invokeAndWait(() -> {
			Assertions.assertFalse(dialog.remove.isEnabled(), "nothing to remove from a search that asks nothing");
			Assertions.assertFalse(dialog.edit.isEnabled(), "a group is not edited, its items are");
			Assertions.assertFalse(dialog.negate.isEnabled(), "the whole search is negated by putting it in a group");
			Assertions.assertTrue(dialog.toggle.isEnabled());

			dialog.addGroup.doClick();
			Assertions.assertEquals(1, QueryEdit.children(dialog.query()).size());
			//the new group is selected: it can be negated, turned to AND, and removed; the next group goes inside it
			Assertions.assertTrue(dialog.negate.isEnabled());
			Assertions.assertTrue(dialog.remove.isEnabled());
			Assertions.assertTrue(dialog.toggle.isEnabled());
			dialog.toggle.doClick();
			Assertions.assertEquals(new QueryNode.Group(QueryNode.Operator.AND, List.of()), QueryEdit.at(dialog.query(), List.of(0)));
			dialog.negate.doClick();
			Assertions.assertInstanceOf(QueryNode.Not.class, QueryEdit.at(dialog.query(), List.of(0)));
			dialog.negate.doClick();
			Assertions.assertInstanceOf(QueryNode.Group.class, QueryEdit.at(dialog.query(), List.of(0)));

			dialog.remove.doClick();
			Assertions.assertEquals(QueryEdit.empty(), dialog.query());
			Assertions.assertFalse(dialog.remove.isEnabled());
		});
	}

	@Test
	void aSavedSearchIsLoadedAndRunWhenItIsChosen() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The window needs a display");
		final SavedSearchStore store = new SavedSearchStore(null);
		store.save(new SavedSearchStore.SavedSearch("Women", new QueryNode.Sex(SexType.FEMALE)));
		store.save(new SavedSearchStore.SavedSearch("Men", new QueryNode.Sex(SexType.MALE)));
		final AdvancedSearchDialog dialog = dialog(new FLEFParser().parse(FLEF), store, record -> {});

		SwingUtilities.invokeAndWait(() -> {
			Assertions.assertEquals(3, dialog.savedCombo.getItemCount(), "the unsaved search and the two saved ones");
			Assertions.assertFalse(dialog.delete.isEnabled(), "the search in the dialog is not a saved one");

			dialog.savedCombo.setSelectedItem("Men");

			Assertions.assertEquals(List.of("I2", "I3"), dialog.found().stream().map(FLEFRecord::getId).toList());
			Assertions.assertEquals(new QueryNode.Sex(SexType.MALE), dialog.query());
			Assertions.assertTrue(dialog.delete.isEnabled());
		});
	}

	@Test
	void theIndividualChosenInTheResultIsShownAndTheDialogCloses() throws Exception{
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "The window needs a display");
		final List<String> shown = new ArrayList<>();
		final AdvancedSearchDialog dialog = dialog(new FLEFParser().parse(FLEF), new SavedSearchStore(null), record -> shown.add(record.getId()));

		SwingUtilities.invokeAndWait(() -> {
			dialog.showSelected();
			Assertions.assertTrue(shown.isEmpty(), "nothing is chosen yet");
			Assertions.assertFalse(dialog.showButton.isEnabled());

			dialog.load(new QueryNode.Name("bruno"));
			Assertions.assertTrue(dialog.showButton.isEnabled(), "the first of the found is selected");
			dialog.showSelected();
		});

		Assertions.assertEquals(List.of("I2"), shown);
		Assertions.assertFalse(dialog.isDisplayable());
	}

}
