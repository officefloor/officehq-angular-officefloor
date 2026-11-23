package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Add the grade to the sheet and record it: GRADE_ADDED. */
public class ApplyGradeAdd {
    public void apply(@Val GradeAddChange change, SettingsRepository repository, Audit audit) {
        repository.addGrade(change.sheetId(), change.grade());
        audit.record("GRADE_ADDED sheet=" + change.sheetId() + " by=" + change.user() + " grade=" + change.grade());
    }
}
