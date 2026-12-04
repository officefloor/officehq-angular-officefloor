package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;
import jakarta.servlet.http.HttpServletRequest;

/** Audits the claim just moved to SETTLED (CLAIM_SETTLED, with the due fixed at settling, n/a when none); the claim goes on to the next step. */
public class RecordClaimSettled {
    public Claim record(@Parameter Claim claim,
            HttpServletRequest request,
            PersonRepository people, Audit audit) {
        ClaimAudit.record(audit, "CLAIM_SETTLED", claim, AuditLine.user(request), people,
                "due=" + (claim.settledDueCents() == null ? "n/a" : Claim.money(claim.settledDueCents())));
        return claim;
    }
}
