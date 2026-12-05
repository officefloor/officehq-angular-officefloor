package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Records, from its from-date (the sheet's today when none is given), the sheet's note threshold. */
public class SaveNoteThreshold {
    public void save(@Val NoteThreshold threshold, @Val Sheet sheet, @Val SettingFrom from, SettingsRepository repository) {
        repository.setNoteThreshold(sheet.id(), from.on(sheet), threshold.cents());
    }
}
