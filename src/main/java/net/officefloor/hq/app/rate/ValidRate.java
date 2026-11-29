package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A checked set of a rate: who sets it, the sheet, the grade, the percent with two decimals and the
 * from-date (null for the beginning of time) and the to-date (null for no end).
 */
public record ValidRate(String user, String sheetId, String grade, BigDecimal pct, LocalDate from, LocalDate to) {
}
