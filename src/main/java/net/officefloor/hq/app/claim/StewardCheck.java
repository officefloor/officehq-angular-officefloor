package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.setting.SettingsRepository;

/** Refuses an approval or rejection of a claim that is not PENDING, or by a user who is not a steward. */
final class StewardCheck {
    private StewardCheck() {
    }

    static void check(Claim claim, SettingsRepository settings, String user, String action)
            throws InvalidClaimStatusException {
        if (claim.status() != ClaimStatus.PENDING) {
            throw new InvalidClaimStatusException("Only a PENDING claim can be " + action + "d; this one is " + claim.status() + ".");
        }
        if (!"steward".equals(settings.role(claim.sheetId(), user))) {
            throw new InvalidClaimStatusException("Only a steward can " + action + " a PENDING claim.");
        }
    }
}
