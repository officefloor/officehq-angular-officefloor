package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Records, from its from-date (the sheet's today when none is given), a grade's own clerk limit. */
public class SaveGradeClerkLimit {
    public void save(@Val GradeClerkLimit limit, @Val Sheet sheet, @Val SettingFrom from, SettingsRepository repository) {
        repository.setGradeClerkLimit(sheet.id(), limit.grade(), from.on(sheet), limit.cents());
    }
}
