package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A validated rate: the grade, the percent with two decimals, and the from-date (null: from the beginning) and to-date (null: no end). */
public record ValidRate(String grade, BigDecimal rate, LocalDate from, LocalDate to) {
}
