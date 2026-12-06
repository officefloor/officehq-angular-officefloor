package net.officefloor.hq.app.grade;

import net.officefloor.hq.app.person.InvalidPersonException;

/** Refuses choosing a retired grade for a person. */
public final class RetiredGradeCheck {
    private RetiredGradeCheck() {
    }

    /** Throws when the grade is retired on the sheet. */
    public static void check(GradeRepository grades, String sheetId, String grade) throws InvalidPersonException {
        if (grade != null && grades.isRetired(sheetId, grade)) {
            throw new InvalidPersonException("The grade " + grade + " is retired and cannot be chosen.");
        }
    }
}
