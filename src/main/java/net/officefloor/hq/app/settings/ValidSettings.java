package net.officefloor.hq.app.settings;

import java.math.BigDecimal;

/**
 * A settings change that passed validation: who, whether the clerk limit changes and to what (null:
 * no limit), the new floor and the new terms (null: left as they are).
 */
public record ValidSettings(String user, boolean clerkLimitChanged, BigDecimal clerkLimit, BigDecimal floor, Integer terms, BigDecimal latePct, boolean policyDateChanged, java.time.LocalDate policyDate,
        boolean periodNumberingFromChanged, java.time.LocalDate periodNumberingFrom) {
}
