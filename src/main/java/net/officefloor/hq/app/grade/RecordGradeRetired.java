package net.officefloor.hq.app.grade;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/** Audits the grade just retired (GRADE_RETIRED); the grade goes on to the next step. */
public class RecordGradeRetired {
    public ValidGrade record(@Parameter ValidGrade grade, @Val Sheet sheet, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("GRADE_RETIRED", sheet.id(), AuditLine.user(request), "grade=" + grade.grade()));
        return grade;
    }
}
