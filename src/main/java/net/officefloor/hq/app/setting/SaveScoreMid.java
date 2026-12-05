package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores the sheet's mid score threshold (blank: none). */
public class SaveScoreMid {
    public void save(@Val ScoreMid threshold, @Val Sheet sheet, SettingsRepository repository) {
        repository.setScoreMid(sheet.id(), threshold.value());
    }
}
