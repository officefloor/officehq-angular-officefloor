package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores the sheet's policy date. */
public class SavePolicyDate {
    public void save(@Val PolicyDate policyDate, @Val Sheet sheet, SettingsRepository repository) {
        repository.setPolicyDate(sheet.id(), policyDate.date());
    }
}
