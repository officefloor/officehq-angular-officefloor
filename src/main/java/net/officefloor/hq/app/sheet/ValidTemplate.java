package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;

/** A validated claim template: a trimmed non-blank name, and an amount and note the claim form takes. */
public record ValidTemplate(String name, BigDecimal amount, String note) {
}
