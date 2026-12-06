package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/** Audits the review just assigned (REVIEW_ASSIGNED, ending user=<user>); the claim goes on. */
public class RecordReviewAssigned {
    public Claim record(@Parameter Claim claim, @Val ValidReviewAssign request, HttpServletRequest http,
            PersonRepository people, Audit audit) {
        ClaimAudit.record(audit, "REVIEW_ASSIGNED", claim, AuditLine.user(http), people, "user=" + request.user());
        return claim;
    }
}
