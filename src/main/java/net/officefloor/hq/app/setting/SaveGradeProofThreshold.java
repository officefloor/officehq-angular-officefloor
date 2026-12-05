package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Records, from its from-date (the sheet's today when none is given), a grade's own proof threshold. */
public class SaveGradeProofThreshold {
    public void save(@Val GradeProofThreshold threshold, @Val Sheet sheet, @Val SettingFrom from, SettingsRepository repository) {
        repository.setGradeProofThreshold(sheet.id(), threshold.grade(), from.on(sheet), threshold.cents());
    }
}
