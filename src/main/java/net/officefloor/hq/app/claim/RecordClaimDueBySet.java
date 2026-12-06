package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/** Audits the claim whose due-by was just set (CLAIM_DUE_BY_SET, naming it) ending old=<old due-by> new=<new due-by>. */
public class RecordClaimDueBySet {
    public Claim record(@Parameter Claim changed, @Val Claim before, HttpServletRequest request,
            PersonRepository people, Audit audit) {
        ClaimAudit.record(audit, "CLAIM_DUE_BY_SET", changed, AuditLine.user(request), people,
                "old=" + before.dueBy(), "new=" + changed.dueBy());
        return changed;
    }
}
