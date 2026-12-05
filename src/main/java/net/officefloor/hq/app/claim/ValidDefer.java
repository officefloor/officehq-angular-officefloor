package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** A deferral read from the body: the date to defer the claim until. */
public record ValidDefer(LocalDate until) {
}
