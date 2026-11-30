package net.officefloor.hq.app.quickadd;

import java.math.BigDecimal;

/** A validated quick-add: the user and the name trimmed, the amount to two decimals. */
public record ValidQuickAdd(String user, String name, BigDecimal amount) {
}
