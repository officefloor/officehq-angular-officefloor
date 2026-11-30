package net.officefloor.hq.app.grade;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the added grade in the audit file, once every rule has let it through. */
public class RecordGradeAdded {
    public void record(@Val ValidGradeAdd add, Audit audit) {
        audit.record("GRADE_ADDED sheet=" + add.sheetId() + " by=" + add.user() + " grade=" + add.grade());
    }
}
