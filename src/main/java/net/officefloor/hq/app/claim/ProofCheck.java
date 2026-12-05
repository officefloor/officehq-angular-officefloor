package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingsRepository;

/**
 * Refuses settling or approving a claim with no proofs whose due (n/a never is) is above the proof threshold in
 * force for it: its person's grade's (the grade in force on the claim's date) in force on the claim's date when
 * one is set, else the sheet's in force then (none: no claim needs a proof).
 */
final class ProofCheck {
    private ProofCheck() {
    }

    static void check(Claim claim, Long due, SettingsRepository settings, PersonRepository people, String action)
            throws InvalidClaimStatusException {
        if (claim.proofs() > 0 || due == null) return;
        Person person = people.find(claim.sheetId(), claim.personId());
        String grade = person == null ? null : person.gradeOn(claim.date());
        Long threshold = settings.proofThresholdFor(claim.sheetId(), grade, claim.date());
        if (threshold != null && due > threshold) {
            throw new InvalidClaimStatusException("The claim's due " + Claim.money(due) + " is above the proof threshold "
                    + Claim.money(threshold) + ": add a proof before it can be " + action + ".");
        }
    }
}
