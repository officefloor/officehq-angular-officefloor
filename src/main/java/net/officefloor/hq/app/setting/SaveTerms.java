package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Records, from its from-date (the sheet's today when none is given), the sheet's terms. */
public class SaveTerms {
    public void save(@Val Terms terms, @Val Sheet sheet, @Val SettingFrom from, SettingsRepository repository) {
        repository.setTerms(sheet.id(), from.on(sheet), terms.days());
    }
}
