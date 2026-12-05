package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingsRepository;

/**
 * Refuses an approval or rejection of a claim that is not PENDING, or by a user who is neither a steward nor the
 * approver of the claim's person.
 */
final class StewardCheck {
    private StewardCheck() {
    }

    static void check(Claim claim, SettingsRepository settings, PersonRepository people, String user, String action)
            throws InvalidClaimStatusException {
        if (claim.status() != ClaimStatus.PENDING) {
            throw new InvalidClaimStatusException("Only a PENDING claim can be " + action + "d; this one is " + claim.status() + ".");
        }
        if (!"steward".equals(settings.role(claim.sheetId(), user)) && !user.equals(people.approver(claim.personId()))) {
            throw new InvalidClaimStatusException("Only a steward or the person's approver can " + action + " a PENDING claim.");
        }
    }
}
