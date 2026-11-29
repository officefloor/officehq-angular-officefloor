package net.officefloor.hq.app.setting;

import net.officefloor.plugin.variable.Val;

/** Stores the sheet's clerk limit (null for none). */
public class SaveSettings {
    public void save(@Val ValidSettings settings, SettingRepository repository) {
        repository.setSetting(settings.sheetId(), SettingRepository.CLERK_LIMIT, settings.clerkLimit(), settings.by());
    }
}
