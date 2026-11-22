package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A change of a plan's amount: set to {@code amount} on {@code changedOn}. */
public record PlanAmendment(LocalDate changedOn, BigDecimal amount) {
}
