package net.officefloor.hq.app.settings;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class ApplyRole {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidRole request, SheetRepository sheets,
            SettingsRepository settings, Audit audit, Out<SettingsResponse> out) throws SheetNotFoundException {
        String id = sheetId.trim();
        if (sheets.today(id).isEmpty()) {
            throw new SheetNotFoundException(id);
        }
        settings.setRole(id, request.name(), request.role());
        audit.change("ROLE_SET", id, request.user(), "user=" + request.name(), "role=" + request.role());
        out.set(settings.settings(id));
    }
}
