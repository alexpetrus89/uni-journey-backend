package com.alex.unijourneybackend.infrastructure.logging;

import java.util.regex.Pattern;

/**
 * What a text must go through before it is written to a log.
 * <ul>
 *   <li>e-mail addresses keep their first letter and domain: {@code m***@example.com}</li>
 *   <li>Italian tax codes (codice fiscale) become {@code [tax code]}</li>
 *   <li>foreign documents become {@code [document]}</li>
 *   <li>a line after the first starts with {@code "  | "}, so a line break sent by a client cannot
 *       start a line that looks like a real log entry (log injection, CWE-117). Stack trace lines
 *       (tab, {@code Caused by:}) stay as they are: neither can be taken for an entry</li>
 *   <li>other control characters, such as terminal escape sequences, become {@code ?}</li>
 * </ul>
 */
final class LogText {

    private static final Pattern EMAIL = Pattern.compile("\\b([A-Za-z0-9._%+-])[A-Za-z0-9._%+-]*@([A-Za-z0-9.-]+\\.[A-Za-z]{2,})\\b");
    private static final Pattern TAX_CODE = Pattern.compile("\\b[A-Z]{6}[0-9LMNPQRSTUV]{2}[A-Z][0-9LMNPQRSTUV]{2}[A-Z][0-9LMNPQRSTUV]{3}[A-Z]\\b");
    private static final Pattern DOCUMENT = Pattern.compile("\\b(PASSPORT|NATIONAL_ID) [A-Z]{2} [A-Z0-9]{4,20}\\b");
    private static final Pattern LINE_BREAK = Pattern.compile("\\R");
    private static final Pattern CONTINUATION = Pattern.compile("\n(?!\t|Caused by: |\\z)");
    private static final Pattern CONTROL = Pattern.compile("[\\p{Cc}&&[^\n\t]]");

    private LogText() {}

    static String sanitize(String text) {
        if (text == null || text.isEmpty()) return text;
        String clean = EMAIL.matcher(text).replaceAll("$1***@$2");
        clean = TAX_CODE.matcher(clean).replaceAll("[tax code]");
        clean = DOCUMENT.matcher(clean).replaceAll("[document]");
        clean = LINE_BREAK.matcher(clean).replaceAll("\n");
        clean = CONTINUATION.matcher(clean).replaceAll("\n  | ");
        return CONTROL.matcher(clean).replaceAll("?");
    }


}
