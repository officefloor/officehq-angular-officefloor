package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Val;

/**
 * Raises the claim's proofs count by one proof of its kind; refused (nothing written) for a SETTLED or VOID
 * claim. The claim as it now is goes on.
 */
public class AddClaimProof {
    public Claim apply(@Val Claim claim, @Val ProofKind kind, ClaimRepository repository)
            throws InvalidClaimStatusException {
        if (claim.status() == ClaimStatus.SETTLED || claim.status() == ClaimStatus.VOID
                || claim.status() == ClaimStatus.DELETED) {
            throw new InvalidClaimStatusException("A proof cannot be added to a " + claim.status() + " claim.");
        }
        return claim.withProofs(repository.addProof(claim.id(), kind.kind()));
    }
}
