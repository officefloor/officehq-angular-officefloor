package net.officefloor.hq.app.settings;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;

public class LoadSettings {
    public void load(@PathVariable("sheetId") String sheetId, SettingsRepository settings,
            Out<SettingsResponse> out) {
        out.set(settings.settings(sheetId.trim()));
    }
}
