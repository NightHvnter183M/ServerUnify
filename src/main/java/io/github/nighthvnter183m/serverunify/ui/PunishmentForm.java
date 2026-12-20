package io.github.nighthvnter183m.serverunify.ui;

import arc.util.Strings;
import io.github.nighthvnter183m.serverunify.moderation.DurationParser;

import java.util.EnumSet;
import java.util.StringJoiner;

final class PunishmentForm {
    enum Reason {
        GRIEFING("Griefing"), CHEATING("Cheating"), SPAM("Spam"),
        HARASSMENT("Harassment"), SABOTAGE("Team sabotage"), NAME("Inappropriate name");

        final String label;

        Reason(String label) {
            this.label = label;
        }
    }

    enum Duration {
        PERMANENT("Permanent"), MONTH("1mo"), WEEK("1w"), THREE_DAYS("3d"),
        DAY("1d"), TWELVE_HOURS("12h"), EIGHT_HOURS("8h");

        final String label;

        Duration(String label) {
            this.label = label;
        }
    }

    final EnumSet<Reason> reasons = EnumSet.noneOf(Reason.class);
    Duration duration = Duration.THREE_DAYS;
    boolean expanded;
    String detail = "";

    static PunishmentForm existing(String reason) {
        var form = new PunishmentForm();
        form.duration = null; // Keep the original expiry until a replacement is chosen.
        // Saved cases have one combined string. Only unpack a prefix in the order we write it.
        for (Reason preset : Reason.values()) {
            if (reason.equals(preset.label)) {
                form.reasons.add(preset);
                reason = "";
                break;
            }
            if (reason.startsWith(preset.label + ", ")) {
                form.reasons.add(preset);
                reason = reason.substring(preset.label.length() + 2);
            }
        }
        form.detail = form.reasons.isEmpty() && reason.equals("Reason unspecified") ? "" : reason;
        return form;
    }

    long editedExpiry(long original, String custom, long now) {
        String text = custom.strip();
        if (text.isEmpty() && duration == null) return original;
        if (text.startsWith("+") || text.startsWith("-")) {
            if (original == -1) throw new IllegalArgumentException("Set a new time for a permanent case.");
            if (text.equals("-1")) throw new IllegalArgumentException("Use -1m for one minute or choose Permanent.");
            int amount = DurationParser.minutes(text.substring(1));
            if (amount < 1) throw new IllegalArgumentException("Enter a positive time adjustment.");
            long adjusted = original + (text.startsWith("+") ? 1L : -1L) * amount * 60_000L;
            if (adjusted <= now) throw new IllegalArgumentException("Use Revoke to end this case.");
            return adjusted;
        }
        int value = minutes(text);
        return value == -1 ? -1 : now + value * 60_000L;
    }

    int minutes(String custom) {
        if (!custom.isBlank()) return DurationParser.minutes(custom);
        return duration == Duration.PERMANENT ? -1 : DurationParser.minutes(duration.label);
    }

    String reason(String custom) {
        StringJoiner parts = new StringJoiner(", ");
        for (Reason reason : reasons) parts.add(reason.label);
        String detail = Strings.stripColors(custom).strip();
        if (!detail.isBlank()) parts.add(detail);
        if (parts.length() > 200) throw new IllegalArgumentException("Shorten the combined reason to 200 characters.");
        return parts.length() == 0 ? "Reason unspecified" : parts.toString();
    }
}
