package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;
import jakarta.servlet.http.HttpServletRequest;

/** Audits the claim just moved to VOID (CLAIM_VOIDED); the claim goes on to the next step. */
public class RecordClaimVoided {
    public Claim record(@Parameter Claim claim,
            HttpServletRequest request,
            PersonRepository people, Audit audit) {
        ClaimAudit.record(audit, "CLAIM_VOIDED", claim, AuditLine.user(request), people);
        return claim;
    }
}
