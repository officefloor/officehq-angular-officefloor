package net.officefloor.hq.app.claim;

/** Moves a claim to a new status, refusing a change its status does not allow. */
final class ClaimStatusChange {
    private ClaimStatusChange() {
    }

    static Claim to(Claim claim, ClaimStatus next, ClaimRepository repository) throws InvalidClaimStatusException {
        if (!claim.status().canBecome(next) || !repository.changeStatus(claim.id(), claim.status(), next)) {
            throw new InvalidClaimStatusException(
                    "A " + claim.status() + " claim cannot become " + next + ".");
        }
        return claim.withStatus(next);
    }
}
