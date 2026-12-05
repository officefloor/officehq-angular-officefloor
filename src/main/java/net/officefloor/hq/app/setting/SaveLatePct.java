package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Records, from its from-date (the sheet's today when none is given), the sheet's late percent. */
public class SaveLatePct {
    public void save(@Val LatePct latePct, @Val Sheet sheet, @Val SettingFrom from, SettingsRepository repository) {
        repository.setLatePct(sheet.id(), from.on(sheet), latePct.basisPoints());
    }
}
