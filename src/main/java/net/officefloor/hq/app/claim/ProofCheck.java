package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.setting.SettingsRepository;

/**
 * Refuses settling or approving a claim with no proofs whose due (n/a never is) is above the sheet's proof
 * threshold in force on the claim's date (none: no claim needs a proof).
 */
final class ProofCheck {
    private ProofCheck() {
    }

    static void check(Claim claim, Long due, SettingsRepository settings, String action)
            throws InvalidClaimStatusException {
        if (claim.proofs() > 0 || due == null) return;
        Long threshold = settings.proofThreshold(claim.sheetId(), claim.date());
        if (threshold != null && due > threshold) {
            throw new InvalidClaimStatusException("The claim's due " + Claim.money(due) + " is above the proof threshold "
                    + Claim.money(threshold) + ": add a proof before it can be " + action + ".");
        }
    }
}
