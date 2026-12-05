package net.officefloor.hq.app.plan;

import java.time.LocalDate;

/** A plan's fields as checked from the body: the start is null when left blank (the sheet's today); the sheet
 * is null when left blank (the plan's own sheet). */
public record PlanFields(long amountCents, LocalDate start, int every, LocalDate end, int day, String sheet) {
}
