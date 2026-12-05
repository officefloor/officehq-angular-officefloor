package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Val;

/**
 * A steward rejects a PENDING claim: it goes back to OPEN, bound again by its person's last statement when that
 * statement included it. Refused, changing nothing, when the claim is not PENDING or the user is neither a steward nor the person's approver.
 */
public class RejectClaim {
    public Claim apply(@Val Claim claim, ClaimRepository repository, SettingsRepository settings,
            PersonRepository people, HttpServletRequest request) throws InvalidClaimStatusException {
        StewardCheck.check(claim, settings, people, AuditLine.user(request), "reject");
        if (!repository.changeStatus(claim.id(), ClaimStatus.PENDING, ClaimStatus.OPEN)) {
            throw new InvalidClaimStatusException("Only a PENDING claim can be rejected.");
        }
        return claim.withStatus(ClaimStatus.OPEN);
    }
}
