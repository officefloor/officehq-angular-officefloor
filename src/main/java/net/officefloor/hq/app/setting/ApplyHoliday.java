package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.variable.Val;

/**
 * Store the holiday, fix again the due-by of every claim not SETTLED or VOID whose due-by is on or after it (by the
 * terms it was fixed with, over the holidays now on the sheet), and record it: HOLIDAY_ADDED, then the rollup lines
 * for any figure that moved.
 */
public class ApplyHoliday {
    public void apply(@Val HolidayChange change, SettingsRepository repository, ClaimRepository claims, Rollup rollup,
            Audit audit) {
        Rollup.Snapshot before = rollup.snapshot(change.sheetId());
        repository.addHoliday(change.sheetId(), change.date());
        claims.refixDueBy(change.sheetId(), change.date());
        audit.record("HOLIDAY_ADDED sheet=" + change.sheetId() + " by=" + change.user() + " date=" + change.date());
        rollup.record(change.sheetId(), change.user(), before);
    }
}
