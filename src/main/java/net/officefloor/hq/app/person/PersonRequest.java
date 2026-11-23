package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** Body of an add or edit of a person: a name, a grade (A, B or C) and the grade's from-date
 *  (yyyy-MM-dd; blank: the sheet's today; an add's first grade applies from the beginning of time
 *  whatever it says). An edit also names the version of the person its form loaded (null on an add).
 *  {@code terms} is the person's own terms in days (blank: none); {@code termDays} the checked terms
 *  (null when blank), set by {@link PersonChecks}.
 *  {@code contact} is the person's contact (trimmed and lower-cased by {@link PersonChecks}; null: none).
 *  {@code tags} are the person's tags (normalised by {@link PersonChecks}, see
 *  {@link net.officefloor.hq.app.claim.ClaimTags#normalise}; null: none).
 *  {@code termsFrom} is the terms' from-date (yyyy-MM-dd; blank: the terms apply from the beginning of
 *  time); {@code termsFromDate} the checked one (null when blank), set by {@link PersonChecks}.
 *  {@code from} is the checked from-date (null when blank), set by {@link PersonChecks}. */
public record PersonRequest(String name, String grade, Long version, String gradeFrom, LocalDate from,
        String terms, Integer termDays, String contact, String tags, String termsFrom, LocalDate termsFromDate) {

    public PersonRequest(String name, String grade, Long version) {
        this(name, grade, version, null, null, null, null, null, null, null, null);
    }
}
