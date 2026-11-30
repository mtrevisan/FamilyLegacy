package io.github.mtrevisan.familylegacy.ui.aiassistant;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;


/** What the model writes is shown as text: never as HTML, with the addresses of the records as links. */
class TranscriptHtmlTest{

	@Test
	void whatTheModelWritesIsNeverTakenAsHtml(){
		final String html = TranscriptHtml.answer("<script>alert(1)</script> & \"quotes\"");

		Assertions.assertFalse(html.contains("<script>"));
		Assertions.assertTrue(html.contains("&lt;script&gt;"));
		Assertions.assertTrue(html.contains("&amp;"));
	}

	@Test
	void theAddressesOfTheRecordsBecomeLinks(){
		final String html = TranscriptHtml.answer("See flef:I9 and flef:E12, not flef: nor flef:?.");

		Assertions.assertTrue(html.contains("<a href=\"flef:I9\">flef:I9</a>"), html);
		Assertions.assertTrue(html.contains("<a href=\"flef:E12\">flef:E12</a>"), html);
		Assertions.assertFalse(html.contains("href=\"flef:\""));
		Assertions.assertTrue(html.contains("not flef: nor"));
	}

	@Test
	void anAddressThatBeginsLikeAnotherOneIsOnlyItself(){
		final String html = TranscriptHtml.answer("flef:I99 flef:I9");

		Assertions.assertTrue(html.contains("<a href=\"flef:I99\">flef:I99</a> <a href=\"flef:I9\">flef:I9</a>"), html);
	}

	@Test
	void listsAndBoldAreShown(){
		final String html = TranscriptHtml.answer("**Result**\n- one\n* two\n\nend");

		Assertions.assertTrue(html.contains("<b>Result</b>"), html);
		Assertions.assertTrue(html.contains("&bull; one"));
		Assertions.assertTrue(html.contains("&bull; two"));
	}

	@Test
	void anUnpairedBoldStaysAsWritten(){
		Assertions.assertEquals("a **b", TranscriptHtml.bold("a **b"));
		Assertions.assertEquals("a <b>b</b> c", TranscriptHtml.bold("a **b** c"));
		Assertions.assertEquals("<b>a</b> and <b>b</b>", TranscriptHtml.bold("**a** and **b**"));
	}

}
