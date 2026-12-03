package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** A validated due-by setting: who asks for it and the claim's new due-by. */
public record ClaimDueBy(String user, LocalDate dueBy) {
}
