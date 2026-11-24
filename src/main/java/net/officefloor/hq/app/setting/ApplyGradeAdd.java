package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/** Add the grade to the sheet; a code that is already one of its grades is refused. */
public class ApplyGradeAdd {

    public void apply(@Val AddedGrade grade, @Val Sheet sheet, SheetRepository sheets) throws InvalidSettingException {
        if (!sheet.addGrade(grade.grade())) {
            throw new InvalidSettingException("Grade " + grade.grade() + " is already a grade.");
        }
        sheets.saveAndFlush(sheet); // the same grade added at once by another user fails here, before anything is audited
    }
}
