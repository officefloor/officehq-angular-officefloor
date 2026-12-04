package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** A claim a person on a sheet makes: an amount in cents (0 or more), a date, a note, its status and its number (null when it has none). */
public record Claim(long id, String sheetId, long personId, long amountCents, LocalDate date, String note,
        ClaimStatus status, Long number) {

    /** The same claim in another status. */
    public Claim withStatus(ClaimStatus next) {
        return new Claim(id, sheetId, personId, amountCents, date, note, next, number);
    }

    /** The same claim with another number (null for none). */
    public Claim withNumber(Long next) {
        return new Claim(id, sheetId, personId, amountCents, date, note, status, next);
    }
}
