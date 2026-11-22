package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A grade's rate on a sheet: a percent with two decimals, in force from {@code from} (null: from the beginning of time). */
public record Rate(String sheetId, String grade, BigDecimal pct, LocalDate from, LocalDate to) {
    /** Whether the rate still applies on a date it would otherwise be in force on: on or before its to-date (if any). */
    public boolean appliesThrough(LocalDate date) {
        return to == null || !date.isAfter(to);
    }
}
