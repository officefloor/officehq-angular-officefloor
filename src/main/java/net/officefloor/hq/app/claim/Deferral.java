package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** The checked date a claim is to be deferred until. */
public record Deferral(LocalDate until) {
}
