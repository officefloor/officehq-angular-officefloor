package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the claim whose late charge was just waived (CLAIM_WAIVED, naming the claim); the claim goes on. */
public class RecordClaimWaived {
    public Claim record(@Parameter Claim claim, HttpServletRequest request, PersonRepository people, Audit audit) {
        ClaimAudit.record(audit, "CLAIM_WAIVED", claim, AuditLine.user(request), people);
        return claim;
    }
}
