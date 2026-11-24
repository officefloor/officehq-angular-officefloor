package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/** Retire the grade on the sheet; a grade already retired is refused. */
public class ApplyGradeRetire {

    public void apply(@Val RetiredGrade grade, @Val Sheet sheet, SheetRepository sheets) throws InvalidSettingException {
        if (!sheet.hasGrade(grade.grade())) {
            throw new InvalidSettingException("The grade must be one of the sheet's grades.");
        }
        if (!sheet.retireGrade(grade.grade())) {
            throw new InvalidSettingException("Grade " + grade.grade() + " is already retired.");
        }
        sheets.saveAndFlush(sheet); // the same grade retired at once by another user fails here, before anything is audited
    }
}
