package net.officefloor.hq.app.settings;

import java.math.BigDecimal;

/** A clerk limit change that passed validation: who, and the limit with two decimals (null: no limit). */
public record ValidClerkLimit(String user, BigDecimal limit) {
}
