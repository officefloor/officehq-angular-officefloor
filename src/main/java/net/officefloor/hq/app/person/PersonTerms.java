package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A person's own terms in days (null for none) from a from-date on. */
public record PersonTerms(Integer terms, LocalDate from) {
}
