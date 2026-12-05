package net.officefloor.hq.app.claim;

/** A claim's external reference must be free on its sheet, compared without regard to case; none is always free. */
final class RefGuard {
    private RefGuard() {
    }

    static void check(String sheetId, String ref, Long exceptId, ClaimRepository repository)
            throws InvalidClaimException {
        if (ref != null && repository.refUsed(sheetId, ref, exceptId)) {
            throw new InvalidClaimException("The reference \"" + ref + "\" is already used on this sheet.");
        }
    }
}
