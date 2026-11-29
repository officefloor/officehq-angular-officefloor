package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** The dates a re-dated claim moved between: the one it had and the one it has now. */
public record Redating(LocalDate from, LocalDate to) {
}
