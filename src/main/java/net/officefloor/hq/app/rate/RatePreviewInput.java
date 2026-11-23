package net.officefloor.hq.app.rate;

import java.math.BigDecimal;

/** A checked rate preview: the grade (A, B or C) and the candidate percent (two decimals). */
public record RatePreviewInput(String grade, BigDecimal pct) {
}
