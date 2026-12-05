package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Moves the claim to VOID, refusing it when the user's role may not void (the permission matrix) or its status
 * does not allow; the claim keeps the number it had (a number is never reused) and goes on to the next step.
 */
public class VoidClaim {
    public Claim apply(@Val Claim claim, ClaimRepository repository, SettingsRepository settings,
            HttpServletRequest request) throws InvalidClaimStatusException {
        if (!settings.allowed(claim.sheetId(), AuditLine.user(request), "void")) {
            throw new InvalidClaimStatusException("Your role may not void a claim.");
        }
        return ClaimStatusChange.to(claim, ClaimStatus.VOID, repository);
    }
}
