package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the added proof in the audit file, once every rule has let it through. */
public class RecordClaimProofAdded {
    public void record(@Val ValidProof request, @Val ClaimResponse claim, ClaimRepository repository, Audit audit) {
        audit.record(ClaimAudit.line("CLAIM_PROOF_ADDED", request.sheetId(), request.user(), claim, claim.number(),
                repository) + " proofs=" + claim.proofs()
                + (request.kindChosen() ? " kind=" + request.kind().label() : ""));
    }
}
