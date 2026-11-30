package net.officefloor.hq.app.grade;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the retired grade in the audit file, once every rule has let it through. */
public class RecordGradeRetired {
    public void record(@Val ValidGradeRetire retire, Audit audit) {
        audit.record("GRADE_RETIRED sheet=" + retire.sheetId() + " by=" + retire.user() + " grade=" + retire.grade());
    }
}
