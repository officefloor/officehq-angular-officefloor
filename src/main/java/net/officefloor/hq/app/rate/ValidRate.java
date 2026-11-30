package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A rate change that passed validation: who, which grade, the percent with two decimals, and the
 *  from-date (null for from the beginning of time) and the to-date (null: no end). */
public record ValidRate(String user, String grade, BigDecimal rate, LocalDate from, LocalDate to) {
}
