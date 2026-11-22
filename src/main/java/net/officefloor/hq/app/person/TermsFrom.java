package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A person's own terms from a date ({@code from} null: from the beginning of time; {@code terms} null: none, so their grade's or the sheet's apply). */
public record TermsFrom(Integer terms, LocalDate from) {
}
