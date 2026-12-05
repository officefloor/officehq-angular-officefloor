package net.officefloor.hq.app.plan;

import java.time.LocalDate;

/** A change of a plan's amount: the sheet's today when it was changed and the new amount in cents. */
public record PlanChange(LocalDate changedOn, long amountCents) {
}
