package net.officefloor.hq.app.plan;

import java.time.LocalDate;

/** A plan's fields once read and checked; the sheet is a descendant its claims are made on, or null (its own). */
public record ValidPlan(long amountCents, LocalDate start, int every, LocalDate end, int day, String sheet) {
}
