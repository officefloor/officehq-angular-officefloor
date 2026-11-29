package net.officefloor.hq.app.claim;

import java.math.BigDecimal;

/**
 * A correction is a claim with a negative amount: it is allowed only when it names, by number, a
 * settled claim of the same person that it corrects.
 */
final class Corrections {

    private Corrections() {
    }

    /** Refuses a correction that does not name a settled claim of the person by number. */
    static void refuse(ClaimRepository repository, String sheetId, long personId, BigDecimal amount,
            Integer corrects) throws InvalidClaimException {
        if (amount.signum() >= 0) return;
        if (corrects == null || !repository.settledNumberOfPerson(sheetId, personId, corrects)) {
            throw new InvalidClaimException("A correction must name the number of a settled claim of this person.");
        }
    }
}
