package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** A validated defer: the user asking for it and the date the claim is deferred until. */
public record ClaimDefer(String user, LocalDate until) {
}
