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
            SettingsRepository settings, net.officefloor.hq.app.claim.ClaimRepository claims,
            net.officefloor.hq.app.statement.Rollup rollup, Audit audit, Out<SettingsResponse> out)
            throws SheetNotFoundException, InvalidSettingException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        LocalDate date = request.date() == null ? today : request.date();
        net.officefloor.hq.app.statement.Rollup.Snapshot before = rollup.take(id);
        if (!settings.addHoliday(id, date)) {
            throw new InvalidSettingException("The holiday " + date + " is already on the list.");
        }
        // the due-by of every live claim on or after the holiday is worked out again over the holidays now
        claims.refixDueBy(id, date);
        audit.change("HOLIDAY_ADDED", id, request.user(), "date=" + date);
        rollup.record(id, request.user(), before);
        out.set(settings.settings(id));
    }
}
