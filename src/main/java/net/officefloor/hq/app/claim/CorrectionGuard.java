package net.officefloor.hq.app.claim;

/**
 * The rules a correction keeps: the claim it names by number is a SETTLED claim of the same person, and the
 * correction does not exceed what remains of that claim — its amount less the amounts of the corrections already
 * made against it (VOID or DELETED ones left out, and the claim being edited, when one is). A claim that is not a
 * correction names none, and passes.
 */
final class CorrectionGuard {
    private CorrectionGuard() {
    }

    static void check(ValidClaim request, String sheetId, long personId, ClaimRepository repository)
            throws InvalidClaimException {
        check(request, sheetId, personId, repository, null);
    }

    static void check(ValidClaim request, String sheetId, long personId, ClaimRepository repository, Long editedId)
            throws InvalidClaimException {
        if (request.corrects() == null) return;
        Claim corrected = repository.findByNumber(sheetId, request.corrects());
        if (corrected == null || corrected.personId() != personId || corrected.status() != ClaimStatus.SETTLED) {
            throw new InvalidClaimException("A correction must name the number of a SETTLED claim of the same person.");
        }
        long remaining = corrected.amountCents();
        for (Claim c : repository.listForPerson(sheetId, personId)) {
            if (editedId != null && c.id() == editedId) continue;
            if (c.status() == ClaimStatus.VOID || c.status() == ClaimStatus.DELETED) continue;
            if (!request.corrects().equals(c.corrects())) continue;
            remaining -= Math.abs(c.amountCents());
        }
        if (Math.abs(request.amountCents()) > remaining) {
            throw new InvalidClaimException("A correction may not exceed what remains of " + request.corrects()
                    + ": " + String.format("%d.%02d", Math.max(remaining, 0) / 100, Math.max(remaining, 0) % 100) + ".");
        }
    }
}
