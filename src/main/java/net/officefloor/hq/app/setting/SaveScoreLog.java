package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores the sheet's score log switch. */
public class SaveScoreLog {
    public void save(@Val ScoreLog log, @Val Sheet sheet, SettingsRepository repository) {
        repository.setScoreLog(sheet.id(), log.on());
    }
}
