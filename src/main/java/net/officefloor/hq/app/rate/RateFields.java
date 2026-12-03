package net.officefloor.hq.app.rate;

import java.math.BigDecimal;

/** A rate once validated: a grade of A, B or C and a percent from 0.00 to 100.00. */
public record RateFields(String grade, BigDecimal rate) {
}
