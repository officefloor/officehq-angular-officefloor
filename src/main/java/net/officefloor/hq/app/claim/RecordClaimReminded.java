package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the claim just reminded (REMIND, naming the claim like every claim line); the claim goes on. */
public class RecordClaimReminded {
    public Claim record(@Parameter Claim claim, HttpServletRequest request, PersonRepository people, Audit audit) {
        ClaimAudit.record(audit, "REMIND", claim, AuditLine.user(request), people);
        return claim;
    }
}
