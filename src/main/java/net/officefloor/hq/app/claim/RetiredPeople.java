package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/** Refuses a claim dated after the retirement date of the person it belongs to. */
final class RetiredPeople {

    private RetiredPeople() {
    }

    static void refuse(ClaimRepository claims, String sheetId, long personId, LocalDate date)
            throws InvalidClaimException {
        LocalDate from = claims.retiredFrom(sheetId, personId);
        if (from != null && date.isAfter(from)) {
            throw new InvalidClaimException("This person is retired from " + from
                    + ": a claim cannot be dated after that.");
        }
    }
}
