package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;
import jakarta.servlet.http.HttpServletRequest;

/** Audits the claim just moved to VOID (CLAIM_VOIDED) with the number it keeps; the claim goes on. */
public class RecordClaimVoided {
    public Claim record(@Parameter Claim claim,
            HttpServletRequest request, ClaimLog log,
            PersonRepository people, Audit audit) {
        log.record(claim, AuditLine.user(request));
        ClaimAudit.record(audit, "CLAIM_VOIDED", claim, AuditLine.user(request), people);
        return claim;
    }
}
