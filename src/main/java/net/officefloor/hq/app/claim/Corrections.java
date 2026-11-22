package net.officefloor.hq.app.claim;

/** A correction (a negative amount) is allowed only when it names a SETTLED claim of the same person. */
final class Corrections {
    private Corrections() {
    }

    static void refuse(ClaimRepository claims, String sheetId, long personId, ClaimChange change)
            throws InvalidClaimException {
        if (change.corrects() == null) {
            return;
        }
        Claim corrected = claims.findByNumber(sheetId, personId, change.corrects())
                .orElseThrow(() -> new InvalidClaimException("No claim no. " + change.corrects() + " of this person to correct"));
        if (corrected.status() != ClaimStatus.SETTLED) {
            throw new InvalidClaimException("Only a SETTLED claim can be corrected; claim no. " + change.corrects() + " is " + corrected.status());
        }
    }
}
