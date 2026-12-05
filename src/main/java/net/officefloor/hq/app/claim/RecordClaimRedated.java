package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/** Audits the claim just re-dated (CLAIM_REDATED, naming it with its new date) ending old=<old date> new=<new date>. */
public class RecordClaimRedated {
    public Claim record(@Parameter Claim redated, @Val Claim before, HttpServletRequest request,
            PersonRepository people, Audit audit) {
        ClaimAudit.record(audit, "CLAIM_REDATED", redated, AuditLine.user(request), people,
                "old=" + before.date(), "new=" + redated.date());
        return redated;
    }
}
