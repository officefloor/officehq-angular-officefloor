package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores the sheet's terms. */
public class SaveTerms {
    public void save(@Val Terms terms, @Val Sheet sheet, SettingsRepository repository) {
        repository.setTerms(sheet.id(), terms.days());
    }
}
