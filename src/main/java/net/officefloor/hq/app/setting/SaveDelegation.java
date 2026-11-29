package net.officefloor.hq.app.setting;

import net.officefloor.plugin.variable.Val;

/** Stores the delegation, made on the sheet's today. */
public class SaveDelegation {
    public void save(@Val ValidDelegation delegation, SettingRepository repository) {
        repository.addDelegation(delegation.sheetId(), delegation.user(), delegation.from(), delegation.to(),
                delegation.by());
    }
}
