package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A plan's fields once valid; start is null when it is to default to the sheet's today. Exactly one of every
 * (every N days) and day (monthly on that day of the month, 1 to 31) is set. sheet is the descendant sheet the claims are
 * generated on (null: the plan's own sheet).
 */
public record PlanFields(BigDecimal amount, LocalDate start, Integer every, Integer day, LocalDate end, String sheet) {
}
