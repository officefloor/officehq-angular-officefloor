package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores a grade's grace days (none: blank) from its from-date. */
public class SaveGradeGrace {
    public void save(@Val GradeGrace grace, @Val Sheet sheet, @Val SettingFrom from, SettingsRepository repository) {
        repository.setGradeGrace(sheet.id(), grace.grade(), from.on(sheet), grace.days());
    }
}
