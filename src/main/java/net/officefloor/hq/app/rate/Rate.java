package net.officefloor.hq.app.rate;

import java.math.BigDecimal;

/** The rate for a grade on a sheet, as stored: a percent with two decimals. */
public record Rate(String sheetId, String grade, BigDecimal pct) {
}
