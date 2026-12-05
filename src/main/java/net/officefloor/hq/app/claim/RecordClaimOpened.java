package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;
import jakarta.servlet.http.HttpServletRequest;

/** Audits the claim just moved to OPEN (CLAIM_OPENED, or CLAIM_REVIEW when it went to REVIEW); the claim goes on to the next step. */
public class RecordClaimOpened {
    public Claim record(@Parameter Claim claim,
            HttpServletRequest request, ClaimLog log,
            PersonRepository people, Audit audit) {
        log.record(claim, AuditLine.user(request));
        ClaimAudit.recordOpened(audit, claim, AuditLine.user(request), people);
        return claim;
    }
}
