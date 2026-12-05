package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the claim just held (CLAIM_HELD) or released (CLAIM_RELEASED), naming the claim; the claim goes on. */
public class RecordClaimHold {
    public Claim record(@Parameter Claim claim, HttpServletRequest request, PersonRepository people, Audit audit) {
        ClaimAudit.record(audit, claim.held() ? "CLAIM_HELD" : "CLAIM_RELEASED", claim, AuditLine.user(request), people);
        return claim;
    }
}
