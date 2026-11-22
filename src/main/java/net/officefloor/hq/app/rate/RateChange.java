package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A validated setting of a grade's rate on a sheet, in force from {@code from} (null: from the beginning of time). */
public record RateChange(String sheetId, String user, String grade, BigDecimal pct, LocalDate from, LocalDate to) {
}
