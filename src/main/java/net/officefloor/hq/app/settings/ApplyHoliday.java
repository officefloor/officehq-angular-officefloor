package net.officefloor.hq.app.settings;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class ApplyHoliday {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidHoliday request, SheetRepository sheets,
            SettingsRepository settings, Audit audit, Out<SettingsResponse> out)
            throws SheetNotFoundException, InvalidSettingException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        LocalDate date = request.date() == null ? today : request.date();
        if (!settings.addHoliday(id, date)) {
            throw new InvalidSettingException("The holiday " + date + " is already on the list.");
        }
        audit.change("HOLIDAY_ADDED", id, request.user(), "date=" + date);
        out.set(settings.settings(id));
    }
}
