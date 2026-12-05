package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Val;

/**
 * A steward waives an OPEN or PENDING claim's late charge: from then on it bears none. Refused (nothing written)
 * for a user who is not a steward, a claim in any other status, or one already waived. The claim as it now is goes on.
 */
public class WaiveClaim {
    public Claim apply(@Val Claim claim, ClaimRepository repository, SettingsRepository settings,
            HttpServletRequest request) throws InvalidClaimStatusException {
        if (!"steward".equals(settings.role(claim.sheetId(), AuditLine.user(request)))) {
            throw new InvalidClaimStatusException("Only a steward can waive a claim's late charge.");
        }
        if (!claim.status().isOpen()) {
            throw new InvalidClaimStatusException("Only an OPEN or PENDING claim's late charge can be waived; this one is "
                    + claim.status() + ".");
        }
        if (claim.waived()) {
            throw new InvalidClaimStatusException("This claim's late charge is already waived.");
        }
        repository.setWaived(claim.id());
        return claim.withWaived();
    }
}
