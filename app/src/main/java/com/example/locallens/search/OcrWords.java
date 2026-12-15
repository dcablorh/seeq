package com.example.locallens.search;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Literal OCR matching, deliberately separate from CLIP similarity scores. */
public final class OcrWords {
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}\\p{M}]+");
    private static final String[] QUOTES = {"\"\"", "“”", "‘’", "''"};

    private OcrWords() {}

    public static boolean strict(String query) {
        String q = query.trim();
        return q.regionMatches(true, 0, "text:", 0, 5) || hasWrapper(q);
    }

    private static boolean hasWrapper(String q) {
        for (String pair : QUOTES) {
            if (q.length() >= 2 && q.charAt(0) == pair.charAt(0)
                    && q.charAt(q.length() - 1) == pair.charAt(1)) return true;
        }
        return false;
    }

    /** Date metadata has already been removed by QueryParser. */
    public static String queryWords(String query) {
        String q = query.trim();
        if (q.regionMatches(true, 0, "text:", 0, 5)) q = q.substring(5).trim();
        if (hasWrapper(q)) q = q.substring(1, q.length() - 1);
        return q.length() <= 512 ? normalize(q, 512) : "";
    }

    public static String normalize(String text, int limit) {
        Matcher terms = WORD.matcher(Normalizer.normalize(text, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT));
        StringBuilder out = new StringBuilder();
        while (terms.find()) {
            String term = terms.group();
            if (out.length() + term.length() + (out.length() == 0 ? 0 : 1) > limit) break;
            if (out.length() > 0) out.append(' ');
            out.append(term);
        }
        return out.toString();
    }

    public static boolean containsPhrase(String normalized, String queryWords) {
        if (queryWords.isEmpty()) return false;
        int from = 0;
        for (int at; (at = normalized.indexOf(queryWords, from)) >= 0; from = at + 1) {
            int end = at + queryWords.length();
            if ((at == 0 || normalized.charAt(at - 1) == ' ')
                    && (end == normalized.length() || normalized.charAt(end) == ' ')) return true;
        }
        return false;
    }
}