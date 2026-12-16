package com.example.locallens.search;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.ResolverStyle;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A deliberately conservative Ghana MoMo receipt extractor. Only explicitly labeled transaction
 * amounts and dates count. Missing or conflicting labels produce unknown, never an inferred match.
 * Raw OCR is not persisted by this extractor; callers can store only the two supported fields.
 */
public final class ReceiptEvidence {
    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    private static final Pattern MOMO = Pattern.compile("\\b(?:momo|mobile\\s+money)\\b", FLAGS);
    private static final Pattern TRANSACTION = Pattern.compile(
            "\\b(?:receipt|transaction\\s+(?:id|date|amount|reference|successful)|amount\\s+(?:sent|paid|received|transferred))\\b", FLAGS);
    private static final String NUMBER = "(?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d{1,2})?";
    private static final String CURRENCY = "(?:GHS|GH\\s*[₵¢]|₵|GH\\s*cedis|cedis)";
    private static final Pattern AMOUNT = Pattern.compile(
            "^\\s*(?:transaction\\s+amount|amount\\s+(?:sent|paid|received|transferred)|amount)\\s*[:=]?\\s*(?:" +
            CURRENCY + "\\s*(" + NUMBER + ")|(" + NUMBER + ")\\s*" + CURRENCY + ")\\s*$", FLAGS);
    private static final Pattern DATE_LINE = Pattern.compile(
            "^\\s*(?:transaction\\s+date|date\\s+of\\s+transaction|date)\\s*[:=]?\\s*(.*?)\\s*$", FLAGS);
    private static final String[] DATE_PATTERNS = {"uuuu-M-d", "d/M/uuuu", "d-M-uuuu", "d MMM uuuu", "d MMMM uuuu"};
    private static final Pattern TIME_SUFFIX = Pattern.compile("\\s+\\d{1,2}:\\d{2}(?::\\d{2})?(?:\\s*[AP]M)?\\s*$", FLAGS);

    public final Long amountPesewas;
    public final Long transactionEpochDay;

    private ReceiptEvidence(Long amountPesewas, Long transactionEpochDay) {
        this.amountPesewas = amountPesewas;
        this.transactionEpochDay = transactionEpochDay;
    }

    public static ReceiptEvidence extract(String rawOcr) {
        if (rawOcr == null) return new ReceiptEvidence(null, null);
        String raw = Normalizer.normalize(rawOcr, Normalizer.Form.NFKC);
        if (!MOMO.matcher(raw).find() || !TRANSACTION.matcher(raw).find())
            return new ReceiptEvidence(null, null);
        Set<Long> amounts = new HashSet<>();
        Set<Long> dates = new HashSet<>();
        String[] lines = raw.split("\\R");
        // A label and its value may occupy adjacent OCR lines, but never skip unrelated lines.
        for (int i = 0; i < lines.length; i++) {
            String current = lines[i];
            String candidate = current;
            if (i + 1 < lines.length && current.trim().matches("(?i)(?:transaction amount|amount (?:sent|paid|received|transferred)|amount|transaction date|date of transaction|date)\\s*[:=]?")) {
                candidate += " " + lines[i + 1].trim();
            }
            Matcher amount = AMOUNT.matcher(candidate);
            if (amount.matches()) {
                Long value = toPesewas(amount.group(1) != null ? amount.group(1) : amount.group(2));
                if (value != null) amounts.add(value);
            }
            Matcher date = DATE_LINE.matcher(candidate);
            if (date.matches()) {
                LocalDate value = parseDate(TIME_SUFFIX.matcher(date.group(1)).replaceFirst(""));
                if (value != null) dates.add(value.toEpochDay());
            }
        }
        return new ReceiptEvidence(unique(amounts), unique(dates));
    }

    public static Long toPesewas(String amount) {
        if (amount == null || !amount.matches(NUMBER)) return null;
        try {
            return new BigDecimal(amount.replace(",", "")).movePointRight(2).longValueExact();
        } catch (ArithmeticException | NumberFormatException e) {
            return null;
        }
    }

    private static LocalDate parseDate(String text) {
        for (String pattern : DATE_PATTERNS) {
            DateTimeFormatter formatter = new DateTimeFormatterBuilder().parseCaseInsensitive()
                    .appendPattern(pattern).toFormatter(Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT);
            try {
                return LocalDate.parse(text.trim(), formatter);
            } catch (java.time.DateTimeException ignored) {
                // Only documented, complete date formats are accepted.
            }
        }
        return null;
    }

    private static Long unique(Set<Long> values) {
        return values.size() == 1 ? values.iterator().next() : null;
    }
}
