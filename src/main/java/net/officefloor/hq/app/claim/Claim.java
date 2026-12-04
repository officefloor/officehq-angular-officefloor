package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** A claim a person on a sheet makes: an amount in cents (0 or more), a date, a note and its status. */
public record Claim(long id, String sheetId, long personId, long amountCents, LocalDate date, String note,
        ClaimStatus status) {

    /** The same claim in another status. */
    public Claim withStatus(ClaimStatus next) {
        return new Claim(id, sheetId, personId, amountCents, date, note, next);
    }
}
