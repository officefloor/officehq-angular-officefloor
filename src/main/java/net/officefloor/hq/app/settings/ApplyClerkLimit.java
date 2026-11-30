package net.officefloor.hq.app.settings;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class ApplyClerkLimit {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidClerkLimit request, SheetRepository sheets,
            SettingsRepository settings, Audit audit, Out<SettingsResponse> out) throws SheetNotFoundException {
        String id = sheetId.trim();
        if (sheets.today(id).isEmpty()) {
            throw new SheetNotFoundException(id);
        }
        settings.setClerkLimit(id, request.limit());
        audit.change("SETTING_CHANGED", id, request.user(), "key=clerk-limit",
                "value=" + (request.limit() == null ? "" : request.limit().toPlainString()));
        out.set(settings.settings(id));
    }
}
