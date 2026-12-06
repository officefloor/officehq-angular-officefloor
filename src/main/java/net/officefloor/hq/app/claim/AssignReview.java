package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Val;

/**
 * A steward (by their own role or a delegation in force) assigns a REVIEW claim's review to a user; refused,
 * changing nothing, for a claim that is not REVIEW or a user who is not a steward. The claim goes on.
 */
public class AssignReview {
    public Claim apply(@Val ValidReviewAssign request, @Val Claim claim, ClaimRepository repository,
            SettingsRepository settings, HttpServletRequest http) throws InvalidClaimStatusException {
        if (claim.status() != ClaimStatus.REVIEW) {
            throw new InvalidClaimStatusException("Only a REVIEW claim can have its review assigned; this one is "
                    + claim.status() + ".");
        }
        if (!"steward".equals(settings.role(claim.sheetId(), AuditLine.user(http)))) {
            throw new InvalidClaimStatusException("Only a steward can assign a claim's review.");
        }
        repository.setReviewAssigned(claim.id(), request.user());
        return claim;
    }
}
