package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A flag once read and checked: its trimmed reason and its until-date (null = the sheet's today). */
public record ValidFlag(String reason, LocalDate until) {

    /** The until-date given, or the sheet's today when none was. */
    public LocalDate untilOr(LocalDate today) {
        return until == null ? today : until;
    }
}
