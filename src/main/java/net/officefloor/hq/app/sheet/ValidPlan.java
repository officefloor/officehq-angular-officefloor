package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A validated plan to add. */
/** Either {@code every} (days) or {@code day} (of the month, 1 to 31) is set, the other null. */
public record ValidPlan(BigDecimal amount, LocalDate start, Integer every, Integer day, LocalDate end) {
}
