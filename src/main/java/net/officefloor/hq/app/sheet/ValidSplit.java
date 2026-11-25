package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;

/** A validated split: the amount split off the claim (two decimals). */
public record ValidSplit(BigDecimal amount) {
}
