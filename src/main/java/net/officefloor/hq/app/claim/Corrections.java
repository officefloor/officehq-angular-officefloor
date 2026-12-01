package net.officefloor.hq.app.claim;

import java.math.BigDecimal;

/**
 * The rule for a correction: it names, by number, a SETTLED claim of the same person, and may not exceed what
 * remains of it.
 */
final class Corrections {
    private Corrections() {
    }

    /**
     * Refuse a correction naming no SETTLED claim of the person, or one larger than what remains of that claim (its
     * amount less the live corrections already made against it, leaving out the claim {@code self} being edited);
     * nothing to check when it corrects none.
     */
    static void refuse(ClaimRepository claims, String sheetId, long personId, String corrects, BigDecimal amount,
            long self) throws InvalidClaimException {
        if (corrects == null) {
            return;
        }
        if (!claims.settledOf(sheetId, personId, corrects)) {
            throw new InvalidClaimException("A correction must name a SETTLED claim of the same person; claim "
                    + corrects + " is not one.");
        }
        BigDecimal remaining = claims.remainingOf(sheetId, personId, corrects, self);
        if (amount != null && amount.negate().compareTo(remaining) > 0) {
            throw new InvalidClaimException("A correction may not exceed what remains of claim " + corrects + ": "
                    + remaining.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString() + ".");
        }
    }
}
