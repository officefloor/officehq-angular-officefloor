package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the claim just deferred (CLAIM_DEFERRED, ending until=<date>); the claim goes on. */
public class RecordClaimDeferred {
    public Claim record(@Parameter Claim claim, HttpServletRequest request, PersonRepository people, Audit audit) {
        ClaimAudit.record(audit, "CLAIM_DEFERRED", claim, AuditLine.user(request), people,
                "until=" + claim.deferredUntil());
        return claim;
    }
}
