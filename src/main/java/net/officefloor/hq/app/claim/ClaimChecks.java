package net.officefloor.hq.app.claim;

/** The claim form's checks, for other packages that hold values to the same rules. */
public final class ClaimChecks {
    private ClaimChecks() {
    }

    /** The checked values of a claim, or the claim form's refusal. */
    public static ValidClaim check(String sheetId, ClaimRequest request, ClaimRepository repository)
            throws InvalidClaimException {
        return ValidateClaim.check(sheetId, request, repository);
    }
}
