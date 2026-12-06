package net.officefloor.hq.app.grade;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Retires the grade on the sheet; refuses (writing nothing) one already retired. The grade goes on. */
public class RetireGrade {
    public ValidGrade retire(@Val ValidGrade grade, @Val Sheet sheet, GradeRepository grades)
            throws InvalidGradeException {
        if (!grades.retire(sheet.id(), grade.grade())) {
            throw new InvalidGradeException("The grade " + grade.grade() + " is already retired.");
        }
        return grade;
    }
}
