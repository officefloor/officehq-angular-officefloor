package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Audits the claim just moved to VOID (CLAIM_VOIDED) with the number it keeps, and — for a claim that was
 * SETTLED — reversed= its frozen figure ("n/a" when none); the claim goes on.
 */
public class RecordClaimVoided {
    public Claim record(@Parameter VoidedClaim voided,
            HttpServletRequest request, ClaimLog log,
            PersonRepository people, Audit audit) {
        Claim claim = voided.claim();
        log.record(claim, AuditLine.user(request));
        if (voided.wasSettled()) {
            Long cents = claim.settledDueCents();
            ClaimAudit.record(audit, "CLAIM_VOIDED", claim, AuditLine.user(request), people,
                    "reversed=" + (cents == null ? "n/a" : Claim.money(cents)));
        } else {
            ClaimAudit.record(audit, "CLAIM_VOIDED", claim, AuditLine.user(request), people);
        }
        return claim;
    }
}
