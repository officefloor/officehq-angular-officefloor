package net.officefloor.hq.app.claim;

/** A correction (a negative amount) is allowed only when it names a SETTLED claim of the same person, and only up to what remains of it. */
final class Corrections {
    private Corrections() {
    }

    static void refuse(ClaimRepository claims, String sheetId, long personId, ClaimChange change)
            throws InvalidClaimException {
        refuse(claims, sheetId, personId, change, null);
    }

    /**
     * As {@link #refuse(ClaimRepository, String, long, ClaimChange)}, and the correction may not exceed what remains of
     * the claim it corrects: its amount less the corrections already made against it (VOID or DELETED ones, and the
     * claim being edited, {@code except}, left out).
     */
    static void refuse(ClaimRepository claims, String sheetId, long personId, ClaimChange change, Long except)
            throws InvalidClaimException {
        if (change.corrects() == null) {
            return;
        }
        Claim corrected = claims.findByNumber(sheetId, personId, change.corrects())
                .orElseThrow(() -> new InvalidClaimException("No claim no. " + change.corrects() + " of this person to correct"));
        if (corrected.status() != ClaimStatus.SETTLED) {
            throw new InvalidClaimException("Only a SETTLED claim can be corrected; claim no. " + change.corrects() + " is " + corrected.status());
        }
        java.math.BigDecimal remaining = corrected.amount();
        for (Claim c : claims.listForPerson(sheetId, personId)) {
            if (change.corrects().equals(c.corrects()) && c.status() != ClaimStatus.VOID && c.status() != ClaimStatus.DELETED
                    && (except == null || c.id() != except)) {
                remaining = remaining.add(c.amount());
            }
        }
        if (change.amount().negate().compareTo(remaining) > 0) {
            throw new InvalidClaimException("The correction exceeds what remains of claim no. " + change.corrects() + ", "
                    + remaining.max(java.math.BigDecimal.ZERO).setScale(2, java.math.RoundingMode.HALF_EVEN).toPlainString());
        }
    }
}
