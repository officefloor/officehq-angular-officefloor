package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Raise the claim's proofs count by one. A SETTLED or VOID claim, or a claim whose due-by falls inside a closed
 *  period, is refused, changing nothing. */
public class ApplyProof {

    public void apply(@Val ProofInput proof, @Val Claim claim, @Val Sheet sheet, ClaimRepository repository, PeriodRepository periods)
            throws InvalidClaimException {
        ClosedPeriods.refuseIfClosed(periods, sheet.getId(), "given a proof", ClaimResponse.dueBy(claim, sheet));
        if (claim.getStatus() == ClaimStatus.SETTLED || claim.getStatus() == ClaimStatus.VOID
                || claim.getStatus() == ClaimStatus.DELETED) {
            throw new InvalidClaimException("A " + claim.getStatus() + " claim cannot be given a proof.");
        }
        claim.addProof(proof.kind());
        repository.save(claim);
    }
}
