package io.github.nighthvnter183m.serverunify.moderation;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DurationParser {
    private static final Pattern PART = Pattern.compile("(\\d+)\\s*(mo|w|d|h|m)\\s*", Pattern.CASE_INSENSITIVE);
    private static final int DAY = 24 * 60;

    private DurationParser() {}

    /** Converts a whole duration to the service's minutes, retaining the old -1 sentinel. */
    public static int minutes(String input) {
        String text = input.strip();
        if (text.equals("-1")) return -1;
        if (text.matches("\\d+")) text += "m";

        Matcher part = PART.matcher(text);
        int total = 0;
        int offset = 0;
        while (offset < text.length()) {
            if (!part.region(offset, text.length()).lookingAt()) throw invalid();
            int unit = switch (part.group(2).toLowerCase(java.util.Locale.ROOT)) {
                case "mo" -> 30 * DAY;
                case "w" -> 7 * DAY;
                case "d" -> DAY;
                case "h" -> 60;
                case "m" -> 1;
                default -> throw invalid();
            };
            try {
                int amount = Integer.parseInt(part.group(1));
                total = Math.addExact(total, Math.multiplyExact(amount, unit));
            } catch (NumberFormatException | ArithmeticException e) {
                throw invalid();
            }
            offset = part.end();
        }
        if (total == 0) throw invalid();
        return total;
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("Invalid duration. Try 1d 8h or 3mo 7d.");
    }
}
