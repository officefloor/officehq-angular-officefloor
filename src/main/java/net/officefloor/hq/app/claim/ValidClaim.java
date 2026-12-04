package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** A claim's fields once read and checked: the amount in cents, the date (null = the sheet's today), the note. */
public record ValidClaim(long amountCents, LocalDate date, String note) {

    /** The date given, or the sheet's today when none was. */
    public LocalDate dateOr(LocalDate today) {
        return date == null ? today : date;
    }
}
