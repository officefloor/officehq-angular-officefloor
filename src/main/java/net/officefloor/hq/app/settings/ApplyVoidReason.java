package net.officefloor.hq.app.settings;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class ApplyVoidReason {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidVoidReason request, SheetRepository sheets,
            SettingsRepository settings, Audit audit, Out<SettingsResponse> out)
            throws SheetNotFoundException, InvalidSettingException {
        String id = sheetId.trim();
        sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        if (!settings.addVoidReason(id, request.reason())) {
            throw new InvalidSettingException("The void reason " + request.reason() + " is already on the list.");
        }
        audit.change("VOID_REASON_ADDED", id, request.user(), "reason=" + request.reason());
        out.set(settings.settings(id));
    }
}
