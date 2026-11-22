package net.officefloor.hq.app.rate;

import java.math.BigDecimal;

/** A validated setting of a grade's rate on a sheet. */
public record RateChange(String sheetId, String user, String grade, BigDecimal pct) {
}
