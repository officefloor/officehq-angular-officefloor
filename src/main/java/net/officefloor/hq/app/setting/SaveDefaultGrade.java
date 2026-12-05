package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores the sheet's default grade (blank: none, so A). */
public class SaveDefaultGrade {
    public void save(@Val DefaultGrade grade, @Val Sheet sheet, SettingsRepository repository) {
        repository.setDefaultGrade(sheet.id(), grade.grade());
    }
}
