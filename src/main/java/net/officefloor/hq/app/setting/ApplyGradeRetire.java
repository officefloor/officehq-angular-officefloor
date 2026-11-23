package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Retire the grade on the sheet and record it: GRADE_RETIRED. People already on it keep it. */
public class ApplyGradeRetire {
    public void apply(@Val GradeRetireChange change, SettingsRepository repository, Audit audit) {
        repository.retireGrade(change.sheetId(), change.grade());
        audit.record("GRADE_RETIRED sheet=" + change.sheetId() + " by=" + change.user() + " grade=" + change.grade());
    }
}
