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
