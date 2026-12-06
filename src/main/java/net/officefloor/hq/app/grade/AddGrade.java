package net.officefloor.hq.app.grade;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Adds the grade to the sheet; refuses (writing nothing) one it already has. The grade goes on. */
public class AddGrade {
    public ValidGrade add(@Val ValidGrade grade, @Val Sheet sheet, GradeRepository grades)
            throws InvalidGradeException {
        if (!grades.add(sheet.id(), grade.grade())) {
            throw new InvalidGradeException("The grade " + grade.grade() + " is already a grade.");
        }
        return grade;
    }
}
