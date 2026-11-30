package net.officefloor.hq.app.settings;

import java.math.BigDecimal;

/** A validated claim template: the name and note trimmed, the amount to two decimals. */
public record ValidTemplate(String user, String name, BigDecimal amount, String note) {
}
