package net.officefloor.hq.app.settings;

import java.math.BigDecimal;

/**
 * A settings change that passed validation: who, whether the clerk limit changes and to what (null:
 * no limit), and the new floor (null: left as it is).
 */
public record ValidSettings(String user, boolean clerkLimitChanged, BigDecimal clerkLimit, BigDecimal floor) {
}
