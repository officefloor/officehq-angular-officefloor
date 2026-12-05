package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores the sheet's late percent. */
public class SaveLatePct {
    public void save(@Val LatePct latePct, @Val Sheet sheet, SettingsRepository repository) {
        repository.setLatePct(sheet.id(), latePct.basisPoints());
    }
}
