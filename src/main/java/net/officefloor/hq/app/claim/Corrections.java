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
            String corrects) throws InvalidClaimException {
        refuse(repository, sheetId, personId, amount, corrects, null);
    }

    /**
     * Refuses a correction that does not name a settled claim of the person by number, or that exceeds
     * what remains of it: its amount less the corrections already made against it (VOID or DELETED ones
     * left out, and the claim being edited, when one is, left out too).
     */
    static void refuse(ClaimRepository repository, String sheetId, long personId, BigDecimal amount,
            String corrects, Long editedId) throws InvalidClaimException {
        if (amount.signum() >= 0) return;
        if (corrects == null || !repository.settledNumberOfPerson(sheetId, personId, corrects)) {
            throw new InvalidClaimException("A correction must name the number of a settled claim of this person.");
        }
        BigDecimal remains = repository.correctableRemainder(sheetId, personId, corrects, editedId);
        if (amount.negate().compareTo(remains) > 0) {
            throw new InvalidClaimException("A correction may not exceed what remains of the claim it corrects: "
                    + remains.max(BigDecimal.ZERO).setScale(2, java.math.RoundingMode.HALF_EVEN).toPlainString() + ".");
        }
    }
}
