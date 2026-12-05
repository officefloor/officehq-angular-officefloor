package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A hold once read and checked: its from-date (null = the sheet's today) and to-date (null = open-ended). */
public record ValidHold(LocalDate from, LocalDate to) {

    /** The from-date given, or the sheet's today when none was. */
    public LocalDate fromOr(LocalDate today) {
        return from == null ? today : from;
    }
}
