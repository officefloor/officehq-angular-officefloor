package net.officefloor.hq.app.plan;

import java.time.LocalDate;

/** A plan's fields as checked from the body: the start is null when left blank (the sheet's today). */
public record PlanFields(long amountCents, LocalDate start, int every, LocalDate end, int day) {
}
