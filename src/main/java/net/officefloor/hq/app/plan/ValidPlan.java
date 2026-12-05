package net.officefloor.hq.app.plan;

import java.time.LocalDate;

/** A plan's fields once read and checked. */
public record ValidPlan(long amountCents, LocalDate start, int every, LocalDate end, int day) {
}
