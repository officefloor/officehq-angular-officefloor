package net.officefloor.hq.app.rate;

import java.math.BigDecimal;

/** A checked set of a rate: who sets it, the sheet, the grade and the percent with two decimals. */
public record ValidRate(String user, String sheetId, String grade, BigDecimal pct) {
}
