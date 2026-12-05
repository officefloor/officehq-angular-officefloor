package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.WatchRepository;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the claim just approved (CLAIM_APPROVED, with the due frozen then, n/a when none); the claim goes on. */
public class RecordClaimApproved {
    public Claim record(@Parameter Claim claim, HttpServletRequest request, ClaimLog log, PersonRepository people, Audit audit, WatchRepository watches) {
        log.record(claim, AuditLine.user(request));
        ClaimAudit.record(audit, "CLAIM_APPROVED", claim, AuditLine.user(request), people,
                "due=" + (claim.settledDueCents() == null ? "n/a" : Claim.money(claim.settledDueCents())));
        WatcherNotices.notify(audit, watches, people, claim, AuditLine.user(request));
        return claim;
    }
}
