package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/** Audits the proof just added (CLAIM_PROOF_ADDED, ending proofs=<count>, then kind=<kind> when one was chosen); the claim goes on. */
public class RecordClaimProofAdded {
    public Claim record(@Parameter Claim claim, @Val ProofKind kind, HttpServletRequest request,
            PersonRepository people, Audit audit) {
        if (kind.chosen()) {
            ClaimAudit.record(audit, "CLAIM_PROOF_ADDED", claim, AuditLine.user(request), people,
                    "proofs=" + claim.proofs(), "kind=" + kind.kind());
        } else {
            ClaimAudit.record(audit, "CLAIM_PROOF_ADDED", claim, AuditLine.user(request), people,
                    "proofs=" + claim.proofs());
        }
        return claim;
    }
}
