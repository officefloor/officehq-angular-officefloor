package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;
import jakarta.servlet.http.HttpServletRequest;

/** Audits the claim as it is after an edit (CLAIM_EDITED); the claim goes on to the next step. */
public class RecordClaimEdited {
    public Claim record(@Parameter Claim claim,
            HttpServletRequest request,
            PersonRepository people, Audit audit) {
        ClaimAudit.record(audit, "CLAIM_EDITED", claim, AuditLine.user(request), people);
        return claim;
    }
}
