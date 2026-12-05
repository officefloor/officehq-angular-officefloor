package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/** Audits the claim just rejected (CLAIM_REJECTED, with the reason given); the claim goes on. */
public class RecordClaimRejected {
    public Claim record(@Parameter Claim claim, @Val RejectRequest body, HttpServletRequest request, ClaimLog log,
            PersonRepository people, Audit audit) {
        log.record(claim, AuditLine.user(request));
        ClaimAudit.record(audit, "CLAIM_REJECTED", claim, AuditLine.user(request), people, "reason=" + body.reason());
        return claim;
    }
}
