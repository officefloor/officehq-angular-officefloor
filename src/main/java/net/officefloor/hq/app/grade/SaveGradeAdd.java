package net.officefloor.hq.app.grade;

import net.officefloor.plugin.variable.Val;

/** Adds the grade to the sheet. */
public class SaveGradeAdd {
    public void save(@Val ValidGradeAdd add, GradeRepository repository) {
        repository.add(add.sheetId(), add.grade(), add.user());
    }
}
