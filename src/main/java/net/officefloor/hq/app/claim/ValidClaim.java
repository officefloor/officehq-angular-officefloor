package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/**
 * A claim's fields once read and checked: the amount in cents (negative for a correction), the date (null = the
 * sheet's today), the note and, for a correction, the number of the claim it corrects (else null), and its external reference (null for none), and its tags (lower-cased, sorted, comma separated; null for none).
 */
public record ValidClaim(long amountCents, LocalDate date, String note, String corrects, String ref, String tags) {

    /** The date given, or the sheet's today when none was. */
    public LocalDate dateOr(LocalDate today) {
        return date == null ? today : date;
    }
}
