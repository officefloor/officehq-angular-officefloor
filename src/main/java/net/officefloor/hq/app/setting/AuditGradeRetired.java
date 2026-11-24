package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the retired grade in the audit file (once it is written). */
public class AuditGradeRetired {

    public void audit(@Val RetiredGrade grade, @Val Sheet sheet, HttpServletRequest http, Audit audit) {
        audit.change("GRADE_RETIRED", sheet.getId(), Audit.user(http), "grade=" + grade.grade());
    }
}
