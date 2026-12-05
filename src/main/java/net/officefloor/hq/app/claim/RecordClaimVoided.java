package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.section.clazz.Parameter;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Audits the claim just moved to VOID (CLAIM_VOIDED) with the number it keeps, and — for a claim that was
 * SETTLED — reversed= its frozen figure ("n/a" when none), then reason= when it was voided with one; the claim goes on.
 */
public class RecordClaimVoided {
    public Claim record(@Parameter VoidedClaim voided,
            HttpServletRequest request, ClaimLog log,
            PersonRepository people, Audit audit) {
        Claim claim = voided.claim();
        log.record(claim, AuditLine.user(request));
        List<String> extra = new ArrayList<>();
        if (voided.wasSettled()) {
            Long cents = claim.settledDueCents();
            extra.add("reversed=" + (cents == null ? "n/a" : Claim.money(cents)));
        }
        if (voided.reason() != null) extra.add("reason=" + voided.reason());
        ClaimAudit.record(audit, "CLAIM_VOIDED", claim, AuditLine.user(request), people, extra.toArray(String[]::new));
        return claim;
    }
}
