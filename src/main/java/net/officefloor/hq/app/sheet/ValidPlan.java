package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A validated plan to add. */
public record ValidPlan(BigDecimal amount, LocalDate start, int every, LocalDate end) {
}
