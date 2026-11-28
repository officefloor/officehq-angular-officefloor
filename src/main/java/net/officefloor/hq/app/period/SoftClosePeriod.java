package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Soft-close a period: its due-total now and each person's are fixed, but claims dated inside it can still
 * be added, edited, opened, settled and voided (a claim added then is a late entry). Needs the same role
 * as a close. A refused soft close writes nothing.
 */
public class SoftClosePeriod {
    public void softClose(@PathVariable("sheetId") String sheetId, @RequestBody ClosePeriodRequest request,
            PeriodRepository periods, net.officefloor.hq.app.setting.SettingRepository settings, Rollup rollup, Audit audit,
            ObjectResponse<PeriodResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        String name = request == null || request.name() == null ? "" : request.name().trim();
        periods.lockSheet(id);
        PeriodResponse period = periods.find(id, name);
        if (period == null) throw new InvalidSheetException("No such period.");
        if (!settings.allowed(id, "close", by))
            throw new InvalidSheetException("Your role may not close a period.");
        if (period.closed()) throw new InvalidSheetException("Period " + name + " is already closed.");
        if (period.soft()) throw new InvalidSheetException("Period " + name + " is already soft-closed.");
        response.send(PeriodCloser.softCloseNow(id, by, period, periods, rollup, audit));
    }
}
