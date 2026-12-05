package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;
import jakarta.servlet.http.HttpServletRequest;

/** Audits the claim just added (CLAIM_ADDED, then LATE_ENTRY for a late entry); the claim goes on to the next step. */
public class RecordClaimAdded {
    public Claim record(@Parameter Claim claim,
            HttpServletRequest request, ClaimLog log,
            PersonRepository people, Audit audit) {
        log.record(claim, AuditLine.user(request));
        ClaimAudit.record(audit, "CLAIM_ADDED", claim, AuditLine.user(request), people);
        if (claim.lateEntry()) {
            ClaimAudit.record(audit, "LATE_ENTRY", claim, AuditLine.user(request), people);
        }
        return claim;
    }
}
