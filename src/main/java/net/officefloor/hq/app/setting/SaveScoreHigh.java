package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores the sheet's high score threshold (blank: none). */
public class SaveScoreHigh {
    public void save(@Val ScoreHigh threshold, @Val Sheet sheet, SettingsRepository repository) {
        repository.setScoreHigh(sheet.id(), threshold.value());
    }
}
