package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A rate once validated: a grade of A, B or C, a percent from 0.00 to 99999.99 and the date it
 * applies from (null: from the beginning of time) and, optionally, the date it
 * applies through (null: open-ended).
 */
public record RateFields(String grade, BigDecimal rate, LocalDate from, LocalDate to) {
}
