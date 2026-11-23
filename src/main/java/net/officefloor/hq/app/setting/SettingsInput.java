package net.officefloor.hq.app.setting;

import java.math.BigDecimal;

/** Validated settings: the clerk limit with two decimals (null: no limit). */
public record SettingsInput(BigDecimal clerkLimit) {
}
