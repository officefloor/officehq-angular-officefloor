package net.officefloor.hq.app.claim;

/**
 * The rule a correction keeps: the claim it names by number is a SETTLED claim of the same person. A claim
 * that is not a correction names none, and passes.
 */
final class CorrectionGuard {
    private CorrectionGuard() {
    }

    static void check(ValidClaim request, String sheetId, long personId, ClaimRepository repository)
            throws InvalidClaimException {
        if (request.corrects() == null) return;
        Claim corrected = repository.findByNumber(sheetId, request.corrects());
        if (corrected == null || corrected.personId() != personId || corrected.status() != ClaimStatus.SETTLED) {
            throw new InvalidClaimException("A correction must name the number of a SETTLED claim of the same person.");
        }
    }
}
