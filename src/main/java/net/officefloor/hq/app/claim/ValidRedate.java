package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** A re-dating read from the body: the claim's new date. */
public record ValidRedate(LocalDate date) {
}
