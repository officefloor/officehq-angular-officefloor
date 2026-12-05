package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;

/**
 * Refuses opening a claim with an empty note whose due (n/a never is) is above the sheet's note threshold in
 * force on the claim's date (none: any claim may be opened without a note).
 */
final class NoteCheck {
    private NoteCheck() {
    }

    static void check(Claim claim, ClaimRepository repository, PersonRepository people, RateRepository rates,
            SettingsRepository settings, SheetRepository sheets) throws InvalidClaimStatusException {
        if (!claim.status().canBecome(ClaimStatus.OPEN)) return; // the status change refuses it
        if (claim.note() != null && !claim.note().isBlank()) return;
        Long threshold = settings.noteThreshold(claim.sheetId(), claim.date());
        if (threshold == null) return;
        Long due = SettlingDue.of(claim, repository, people, rates, settings, sheets);
        if (due != null && due > threshold) {
            throw new InvalidClaimStatusException("The claim's due " + Claim.money(due) + " is above the note threshold "
                    + Claim.money(threshold) + ": give it a note before it can be opened.");
        }
    }
}
