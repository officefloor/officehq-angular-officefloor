package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** The date a re-dated claim had before it was re-dated. */
public record RedatedFrom(LocalDate date) {
}
