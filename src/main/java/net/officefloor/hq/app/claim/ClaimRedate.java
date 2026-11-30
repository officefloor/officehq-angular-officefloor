package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** A validated re-dating: who asks for it and the claim's new date. */
public record ClaimRedate(String user, LocalDate date) {
}
