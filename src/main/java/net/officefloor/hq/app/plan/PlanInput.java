package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A plan's checked values; {@code start} is null when it takes the sheet's today. A monthly plan has
 *  {@code day} (1 to 31) and every 0; a plan every N days has {@code day} null. */
public record PlanInput(BigDecimal amount, LocalDate start, int every, Integer day, LocalDate end) {
}
