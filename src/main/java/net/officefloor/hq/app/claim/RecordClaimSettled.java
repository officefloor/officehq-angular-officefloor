package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.WatchRepository;
import net.officefloor.plugin.section.clazz.Parameter;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Audits the claim just settled: moved to SETTLED (CLAIM_SETTLED, with the due fixed at settling, n/a when none),
 * or to PENDING above the clerk limit (CLAIM_PENDING); the claim goes on to the next step.
 */
public class RecordClaimSettled {
    public Claim record(@Parameter Claim claim,
            HttpServletRequest request, ClaimLog log,
            PersonRepository people, Audit audit, WatchRepository watches) {
        return record(claim, null, request, log, people, audit, watches);
    }

    /** As above; settled as of a date (null: now), CLAIM_SETTLED gains on=<date> at its end. */
    static Claim record(Claim claim, java.time.LocalDate on, HttpServletRequest request, ClaimLog log,
            PersonRepository people, Audit audit, WatchRepository watches) {
        log.record(claim, AuditLine.user(request));
        if (claim.status() == ClaimStatus.PENDING) {
            ClaimAudit.record(audit, "CLAIM_PENDING", claim, AuditLine.user(request), people);
            return claim;
        }
        String due = "due=" + (claim.settledDueCents() == null ? "n/a" : Claim.money(claim.settledDueCents()));
        if (on == null) {
            ClaimAudit.record(audit, "CLAIM_SETTLED", claim, AuditLine.user(request), people, due);
        } else {
            ClaimAudit.record(audit, "CLAIM_SETTLED", claim, AuditLine.user(request), people, due, "on=" + on);
        }
        WatcherNotices.notify(audit, watches, people, claim, AuditLine.user(request));
        return claim;
    }
}
