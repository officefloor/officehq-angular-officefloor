package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the proof just added (CLAIM_PROOF_ADDED, ending proofs=<count>); the claim goes on. */
public class RecordClaimProofAdded {
    public Claim record(@Parameter Claim claim, HttpServletRequest request, PersonRepository people, Audit audit) {
        ClaimAudit.record(audit, "CLAIM_PROOF_ADDED", claim, AuditLine.user(request), people,
                "proofs=" + claim.proofs());
        return claim;
    }
}
