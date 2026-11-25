package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A validated setting change: the key and its value, null when cleared; a date setting carries its date instead.
 *  {@code from} is the from-date given for a dated setting, null when none was (it then applies from the sheet's
 *  today). */
public record ValidSetting(String key, BigDecimal value, LocalDate date, LocalDate from) {
    public ValidSetting(String key, BigDecimal value, LocalDate date) {
        this(key, value, date, null);
    }

    public ValidSetting(String key, BigDecimal value) {
        this(key, value, null, null);
    }

    /** Whether the setting is recorded by from-date (all but the policy date and period numbering from). */
    public boolean dated() {
        return !ValidateSetting.POLICY_DATE.equals(key) && !ValidateSetting.PERIOD_NUMBERING_FROM.equals(key);
    }

    /** The value as audited: blank when cleared. */
    public String text() {
        return date != null ? date.toString() : value == null ? "" : value.toPlainString();
    }
}
