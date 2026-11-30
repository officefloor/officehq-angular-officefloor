package net.officefloor.hq.app.rate;

import java.math.BigDecimal;

/** A rate preview that passed validation: the grade and the candidate percent with two decimals. */
public record ValidRatePreview(String grade, BigDecimal rate) {
}
