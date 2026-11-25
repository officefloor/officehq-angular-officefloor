package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;

/** A validated rate: the grade and the percent with two decimals. */
public record ValidRate(String grade, BigDecimal rate) {
}
