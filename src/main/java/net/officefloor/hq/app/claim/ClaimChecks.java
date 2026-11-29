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

    /**
     * The claim form's refusals of a claim of the person on the date: inside a closed period (by its
     * due-by), or after the person's retirement (or within a past one).
     */
    public static void refuseOn(net.officefloor.hq.app.period.PeriodRepository periods, ClaimRepository claims,
            String sheetId, long personId, java.time.LocalDate date) throws InvalidClaimException {
        ClosedPeriods.refuse(periods, sheetId, claims.dueByOf(sheetId, personId, date));
        RetiredPeople.refuse(claims, sheetId, personId, date);
    }

    /** Records an added claim in the audit file as the claim form does (CLAIM_ADDED, then LATE_ENTRY when late). */
    public static void recordAdded(net.officefloor.hq.app.Audit audit, ValidClaim request, Claim claim,
            ClaimRepository repository) {
        audit.record(ClaimAudit.added(request, ClaimResponse.from(claim), repository));
        if (claim.lateEntry()) audit.record(ClaimAudit.line("LATE_ENTRY", request, ClaimResponse.from(claim), repository));
    }
}
