package net.officefloor.hq.app.sheet;

import java.time.LocalDate;

/** A validated deferral: the date the claim is deferred until. */
public record ValidDefer(LocalDate until) {
}
