package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A retirement once read and checked: the date it is from (null = the sheet's today). */
public record ValidRetirement(LocalDate from) {

    /** The date given, or the sheet's today when none was. */
    public LocalDate fromOr(LocalDate today) {
        return from == null ? today : from;
    }
}
