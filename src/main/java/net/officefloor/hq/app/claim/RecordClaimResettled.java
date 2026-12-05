package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.WatchRepository;
import net.officefloor.plugin.section.clazz.Parameter;

/** Logs the re-settled claim's new SETTLED line and audits CLAIM_RESETTLED (old= new=); the claim goes on. */
public class RecordClaimResettled {
    public Claim record(@Parameter ResettledClaim resettled, HttpServletRequest request, ClaimLog log,
            PersonRepository people, Audit audit, WatchRepository watches) {
        Claim claim = resettled.claim();
        String user = AuditLine.user(request);
        log.record(claim, user);
        ClaimAudit.record(audit, "CLAIM_RESETTLED", claim, user, people,
                "old=" + money(resettled.oldDueCents()), "new=" + money(claim.settledDueCents()));
        WatcherNotices.notify(audit, watches, people, claim, user);
        return claim;
    }

    private static String money(Long cents) {
        return cents == null ? "n/a" : Claim.money(cents);
    }
}
