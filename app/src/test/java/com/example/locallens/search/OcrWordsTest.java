package com.example.locallens.search;

import org.junit.Test;
import static org.junit.Assert.*;

public class OcrWordsTest {
    @Test public void quoteAndTextPrefixSignalLiteralMatching() {
        assertTrue(OcrWords.strict(" \"invoice 104\" "));
        assertTrue(OcrWords.strict("text: receipt"));
        assertTrue(OcrWords.strict("“momo confirmed”"));
        assertFalse(OcrWords.strict("red wristwatch on a desk"));
        assertEquals("invoice 104", OcrWords.queryWords("TEXT: “Invoice #１０４”"));
        assertEquals("", OcrWords.queryWords("text: #"));
    }

    @Test public void literalMatchesUseWholeWordsAndOrder() {
        String ocr = OcrWords.normalize("MOMO confirmed — Invoice #104, café.", 4096);
        assertTrue(OcrWords.containsPhrase(ocr, "invoice 104"));
        assertFalse(OcrWords.containsPhrase(ocr, "invoice 10"));
        assertFalse(OcrWords.containsPhrase(ocr, "voice"));
        assertFalse(OcrWords.containsPhrase(ocr, "104 invoice"));
        assertTrue(OcrWords.containsPhrase(ocr, "café"));
        assertFalse(OcrWords.containsPhrase(ocr, "cafe"));
    }

    @Test public void textCapNeverStoresPartOfAToken() {
        assertEquals("abc", OcrWords.normalize("abc defg", 6));
        assertEquals("", OcrWords.queryWords("a".repeat(513)));
    }
}