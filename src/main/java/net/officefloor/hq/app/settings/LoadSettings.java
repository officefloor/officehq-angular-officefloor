package net.officefloor.hq.app.settings;

import net.officefloor.plugin.variable.Out;
import net.officefloor.hq.app.asof.AsOfView;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

public class LoadSettings {
    public void load(@PathVariable("sheetId") String sheetId, SettingsRepository settings,
            @RequestParam(name = AsOfView.PARAM, required = false) String asOf, @RequestParam(name = AsOfView.PREVIEW, required = false) String preview, AsOfView view,
            Out<SettingsResponse> out) {
        String id = sheetId.trim();
        out.set(view.read(id, asOf, preview, () -> settings.settings(id)));
    }
}
