package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/**
 * A steward reviews a REVIEW claim: it becomes OPEN and takes its number (who opened it stays as it was); the
 * claim as it now is goes on. Refused, changing nothing, when the claim is not REVIEW or the user is not a steward.
 */
public class ReviewClaim {
    public Claim apply(@Val Claim claim, ClaimRepository repository, SheetRepository sheets,
            SettingsRepository settings, PeriodRepository periods, HttpServletRequest request)
            throws InvalidClaimStatusException {
        return OpenClaim.review(claim, repository, AuditLine.user(request), sheets, settings, periods);
    }
}
