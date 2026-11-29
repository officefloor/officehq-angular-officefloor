package net.officefloor.hq.app.claim;

import java.time.LocalDate;

/**
 * Refuses a claim dated after the retirement date of the person it belongs to, or dated after the
 * from-date and before the day unretired of one of their past retirements.
 */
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
        for (LocalDate[] past : claims.pastRetirements(sheetId, personId)) {
            if (date.isAfter(past[0]) && date.isBefore(past[1])) {
                throw new InvalidClaimException("This person was retired from " + past[0] + " to " + past[1]
                        + ": a claim cannot be dated between those.");
            }
        }
    }
}
