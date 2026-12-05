package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the claim just reviewed: CLAIM_REVIEWED (no number), then CLAIM_OPENED with its number; the claim goes on. */
public class RecordClaimReviewed {
    public Claim record(@Parameter Claim claim, HttpServletRequest request, ClaimLog log,
            PersonRepository people, Audit audit) {
        String user = AuditLine.user(request);
        log.record(claim, user);
        ClaimAudit.record(audit, "CLAIM_REVIEWED", claim.withNumber(null), user, people);
        ClaimAudit.record(audit, "CLAIM_OPENED", claim, user, people);
        return claim;
    }
}
