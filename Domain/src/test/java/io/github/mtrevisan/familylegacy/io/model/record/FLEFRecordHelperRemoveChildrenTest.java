package io.github.mtrevisan.familylegacy.io.model.record;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


class FLEFRecordHelperRemoveChildrenTest{

	private static FLEFRecord parentWithThreeItems(){
		final FLEFRecord parent = FLEFRecord.createMainRecord("X1", "x");
		parent.forceAddChild(FLEFRecord.createChildWithTagAndValue("item", "a"));
		parent.forceAddChild(FLEFRecord.createChildWithTagAndValue("item", "b"));
		parent.forceAddChild(FLEFRecord.createChildWithTagAndValue("item", "c"));
		parent.forceAddChild(FLEFRecord.createChildWithTagAndValue("other", "z"));
		return parent;
	}


	@Test
	void wildcardRemovesEveryMatch(){
		final FLEFRecord parent = parentWithThreeItems();

		Assertions.assertTrue(FLEFRecordHelper.removeChildren(parent, "item[*]"));

		Assertions.assertEquals(1, parent.getChildren().size());
		Assertions.assertEquals("other", parent.getChildren().get(0).getTag());
	}

	@Test
	void plainTagRemovesEveryMatch(){
		final FLEFRecord parent = parentWithThreeItems();

		Assertions.assertTrue(FLEFRecordHelper.removeChildren(parent, "item"));

		Assertions.assertEquals(1, parent.getChildren().size());
	}

}
