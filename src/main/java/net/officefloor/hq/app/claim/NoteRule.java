package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import net.officefloor.hq.app.setting.SettingRepository;

/** A claim whose due is above the note threshold in force on its date cannot be opened with an empty note (n/a is within any threshold). */
final class NoteRule {
    private NoteRule() {
    }

    static boolean allowsOpen(Claim claim, ClaimRepository repository, SettingRepository settings) {
        if (claim.note() != null && !claim.note().trim().isEmpty()) return true;
        BigDecimal threshold = settings.noteThresholdOn(claim.sheetId(), claim.date());
        if (threshold == null) return true;
        BigDecimal due = repository.due(claim);
        return due == null || due.compareTo(threshold) <= 0;
    }
}
