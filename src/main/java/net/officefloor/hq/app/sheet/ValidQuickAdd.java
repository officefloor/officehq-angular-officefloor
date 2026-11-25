package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;

/** A validated quick-add: the trimmed name and the amount with two decimals. */
public record ValidQuickAdd(String name, BigDecimal amount) {
}
