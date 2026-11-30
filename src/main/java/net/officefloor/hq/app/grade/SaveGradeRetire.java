package net.officefloor.hq.app.grade;

import net.officefloor.plugin.variable.Val;

/** Retires the grade on the sheet. */
public class SaveGradeRetire {
    public void save(@Val ValidGradeRetire retire, GradeRepository repository) {
        repository.retire(retire.sheetId(), retire.grade(), retire.user());
    }
}
