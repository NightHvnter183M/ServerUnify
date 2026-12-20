package io.github.nighthvnter183m.serverunify.ui;

import io.github.nighthvnter183m.serverunify.moderation.DurationParser;
import org.junit.jupiter.api.Test;

import static io.github.nighthvnter183m.serverunify.ui.PunishmentForm.*;
import static org.junit.jupiter.api.Assertions.*;

class PunishmentFormTest {
    @Test
    void supportsCompoundAndLegacyDurations() {
        assertEquals(1920, DurationParser.minutes("1d 8h"));
        assertEquals(97 * 1440, DurationParser.minutes("3mo 7d"));
        assertEquals(8 * 1440 + 125, DurationParser.minutes(" 1W1D 2h 5m "));
        assertEquals(90, DurationParser.minutes("90"));
        assertEquals(-1, DurationParser.minutes("-1"));
    }

    @Test
    void rejectsIncompleteNonpositiveAndOverflowingDurations() {
        for (String invalid : new String[]{"", "0", "0h", "1d 3", "-2", "1h -1m", "1.5d", "2days", "d1",
                "1d!2h", "2147483647m 1m", "999999999mo", "9999999999999"}) {
            assertThrows(IllegalArgumentException.class, () -> DurationParser.minutes(invalid), invalid);
        }
    }

    @Test
    void customTextOverridesEveryPreset() {
        var form = new PunishmentForm();
        assertEquals(4320, form.minutes(" "));
        int[] expected = {-1, 43200, 10080, 4320, 1440, 720, 480};
        for (Duration duration : Duration.values()) {
            form.duration = duration;
            assertEquals(expected[duration.ordinal()], form.minutes(""));
            assertEquals(60, form.minutes("1h"));
            assertThrows(IllegalArgumentException.class, () -> form.minutes("bad"));
        }
    }

    @Test
    void reasonLimitAppliesToTheWholeCase() {
        var form = new PunishmentForm();
        assertEquals("Reason unspecified", form.reason(" [red]  "));
        assertEquals("detail", form.reason(" detail "));
        form.reasons.add(Reason.SPAM);
        assertEquals(200, form.reason("x".repeat(194)).length());
        assertThrows(IllegalArgumentException.class, () -> form.reason("x".repeat(195)));
    }
}
