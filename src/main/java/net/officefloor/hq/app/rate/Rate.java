package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A rate for a grade on a sheet, as stored: a percent with two decimals, in force from its from-date
 * (null for the beginning of time) through its to-date (null for no end); its version is how many
 * versions it has (the newest being the rate in force).
 */
public record Rate(String sheetId, String grade, BigDecimal pct, LocalDate from, LocalDate to, int version) {
}
