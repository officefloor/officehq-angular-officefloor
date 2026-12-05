package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingsRepository;

/**
 * Refuses settling or approving a claim whose due (n/a never is) is above the proof threshold in force for it
 * (its person's grade's — the grade in force on the claim's date — in force on the claim's date when one is set,
 * else the sheet's in force then; none: no claim needs a proof) while it has no proofs, or, while the sheet's
 * proof kinds are set, while it lacks a proof of one of the listed kinds.
 */
final class ProofCheck {
    private ProofCheck() {
    }

    static void check(Claim claim, Long due, SettingsRepository settings, PersonRepository people,
            ClaimRepository claims, String action) throws InvalidClaimStatusException {
        if (due == null) return;
        java.util.List<String> kinds = settings.proofKinds(claim.sheetId());
        if (claim.proofs() > 0 && kinds.isEmpty()) return;
        Person person = people.find(claim.sheetId(), claim.personId());
        String grade = person == null ? null : person.gradeOn(claim.date());
        Long threshold = settings.proofThresholdFor(claim.sheetId(), grade, claim.date());
        if (threshold == null || due <= threshold) return;
        if (claim.proofs() <= 0) {
            throw new InvalidClaimStatusException("The claim's due " + Claim.money(due) + " is above the proof threshold "
                    + Claim.money(threshold) + ": add a proof before it can be " + action + ".");
        }
        int photos = Math.min(claim.proofs(), claims.photoProofs(claim.id()));
        for (String kind : kinds) {
            int count = "photo".equals(kind) ? photos : claim.proofs() - photos;
            if (count <= 0) {
                throw new InvalidClaimStatusException("The claim's due " + Claim.money(due)
                        + " is above the proof threshold " + Claim.money(threshold) + ": add a " + kind
                        + " proof before it can be " + action + ".");
            }
        }
    }
}
