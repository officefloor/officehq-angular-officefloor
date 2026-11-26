package net.officefloor.hq.app.sheet;

import java.time.LocalDate;

/** A validated due-by to set on a claim. */
public record ValidDueBy(LocalDate dueBy) {
}
