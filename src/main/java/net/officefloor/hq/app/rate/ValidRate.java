package net.officefloor.hq.app.rate;

import java.math.BigDecimal;

/** A rate change that passed validation: who, which grade, and the percent with two decimals. */
public record ValidRate(String user, String grade, BigDecimal rate) {
}
