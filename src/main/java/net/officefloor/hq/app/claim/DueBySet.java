package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** The due-by a claim had before it was set directly. */
public record DueBySet(LocalDate old) {
}
