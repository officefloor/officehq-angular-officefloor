package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A plan's fields once valid; start is null when it is to default to the sheet's today. */
public record PlanFields(BigDecimal amount, LocalDate start, int every, LocalDate end) {
}
