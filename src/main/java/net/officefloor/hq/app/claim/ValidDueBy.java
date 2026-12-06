package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** A due-by read from the body: the claim's new due-by. */
public record ValidDueBy(LocalDate dueBy) {
}
