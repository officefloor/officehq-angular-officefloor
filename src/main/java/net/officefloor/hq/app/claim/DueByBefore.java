package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** The due-by a claim had before a steward set it directly. */
public record DueByBefore(LocalDate dueBy) {
}
