package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A plan's checked values; {@code start} is null when it takes the sheet's today. */
public record PlanInput(BigDecimal amount, LocalDate start, int every, LocalDate end) {
}
