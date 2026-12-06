package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Val;

/**
 * A steward sets a DRAFT, OPEN or PENDING claim's due-by directly. The due-by stays as set: a holiday added later
 * does not move it; overdue, the late charge, grace and the claim's period follow it. Refused, changing nothing, for
 * a user who is not a steward, a claim in any other status, or a new due-by inside a closed period (a claim whose
 * due-by is in a closed period is refused before). The claim as it now is goes on.
 */
public class SetClaimDueBy {
    public Claim apply(@Val ValidDueBy body, @Val Claim claim, ClaimRepository repository,
            SettingsRepository settings, PeriodRepository periods, HttpServletRequest request)
            throws InvalidClaimStatusException, ClaimInClosedPeriodException {
        if (!"steward".equals(settings.role(claim.sheetId(), AuditLine.user(request)))) {
            throw new InvalidClaimStatusException("Only a steward can set a claim's due-by.");
        }
        if (claim.status() != ClaimStatus.DRAFT && !claim.status().isOpen()) {
            throw new InvalidClaimStatusException("Only a DRAFT, OPEN or PENDING claim's due-by can be set; this one is "
                    + claim.status() + ".");
        }
        ClosedPeriodGuard.check(claim.sheetId(), body.dueBy(), periods);
        if (!repository.setDueBy(claim, body.dueBy())) {
            throw new InvalidClaimStatusException("The claim changed meanwhile; its due-by was not set.");
        }
        return claim.withDueBy(body.dueBy());
    }
}
