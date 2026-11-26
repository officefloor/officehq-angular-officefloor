package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;

/** A validated claim share: a person's id and a share percent, two decimals, 0.01 to 100.00. */
public record ValidShare(long personId, BigDecimal share) {
}
