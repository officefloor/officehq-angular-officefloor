package net.officefloor.hq.app.grade;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/** Audits the grade just added (GRADE_ADDED); the grade goes on to the next step. */
public class RecordGradeAdded {
    public ValidGrade record(@Parameter ValidGrade grade, @Val Sheet sheet, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("GRADE_ADDED", sheet.id(), AuditLine.user(request), "grade=" + grade.grade()));
        return grade;
    }
}
