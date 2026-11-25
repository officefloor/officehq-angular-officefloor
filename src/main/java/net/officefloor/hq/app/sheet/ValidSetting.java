package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A validated setting change: the key and its value, null when cleared; a date setting carries its date instead. */
public record ValidSetting(String key, BigDecimal value, LocalDate date) {
    public ValidSetting(String key, BigDecimal value) {
        this(key, value, null);
    }

    /** The value as audited: blank when cleared. */
    public String text() {
        return date != null ? date.toString() : value == null ? "" : value.toPlainString();
    }
}
