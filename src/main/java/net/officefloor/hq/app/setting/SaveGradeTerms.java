package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores a grade's own terms (none: the grade uses the sheet's terms). */
public class SaveGradeTerms {
    public void save(@Val GradeTerms terms, @Val Sheet sheet, SettingsRepository repository) {
        repository.setGradeTerms(sheet.id(), terms.grade(), terms.days());
    }
}
