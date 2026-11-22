package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Store the void reason and record it. */
public class ApplyVoidReason {
    public void apply(@Val VoidReasonChange change, SettingsRepository repository, Audit audit) {
        repository.addVoidReason(change.sheetId(), change.reason());
        audit.record("VOID_REASON_ADDED sheet=" + change.sheetId() + " by=" + change.user() + " reason=" + change.reason());
    }
}
