package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;

/** Logs the claim's new status (DELETED) and audits it (CLAIM_DELETED); the claim goes on to the next step. */
public class RecordClaimDeleted {
    public Claim record(@Parameter Claim claim, HttpServletRequest request, ClaimLog log, PersonRepository people,
            Audit audit) {
        log.record(claim, AuditLine.user(request));
        ClaimAudit.record(audit, "CLAIM_DELETED", claim, AuditLine.user(request), people);
        return claim;
    }
}
