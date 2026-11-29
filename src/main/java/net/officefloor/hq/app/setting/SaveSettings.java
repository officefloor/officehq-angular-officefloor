package net.officefloor.hq.app.setting;

import net.officefloor.plugin.variable.Val;

/** Stores the settings the save changes: the clerk limit (null for none) and the floor. */
public class SaveSettings {
    public void save(@Val ValidSettings settings, SettingRepository repository) {
        if (settings.setClerkLimit()) {
            repository.setSetting(settings.sheetId(), SettingRepository.CLERK_LIMIT, settings.clerkLimit(),
                    settings.by());
        }
        if (settings.setFloor()) {
            repository.setSetting(settings.sheetId(), SettingRepository.FLOOR, settings.floor(), settings.by());
        }
    }
}
