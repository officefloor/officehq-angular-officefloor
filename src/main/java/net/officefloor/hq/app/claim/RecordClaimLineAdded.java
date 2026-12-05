package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/** Audits the line just added (CLAIM_LINE_ADDED, naming the claim with its new amount, then label= qty= unit=); the claim goes on. */
public class RecordClaimLineAdded {
    public Claim record(@Parameter Claim claim, @Val ValidClaimLine line, HttpServletRequest request,
            PersonRepository people, Audit audit) {
        ClaimAudit.record(audit, "CLAIM_LINE_ADDED", claim, AuditLine.user(request), people,
                "label=" + line.label(), "qty=" + line.qty(), "unit=" + Claim.money(line.unitCents()));
        return claim;
    }
}
