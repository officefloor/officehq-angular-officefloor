package net.officefloor.hq.app.period;

import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Reopen a closed or soft-closed period, by a steward only: its due-total is live again and claims dated inside it can
 * change again. A refused reopen writes nothing.
 */
public class ReopenPeriod {
    public void reopen(@PathVariable("sheetId") String sheetId, @RequestBody ClosePeriodRequest request,
            PeriodRepository periods, SettingRepository settings, Audit audit,
            ObjectResponse<PeriodResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        String name = request == null || request.name() == null ? "" : request.name().trim();
        periods.lockSheet(id);
        PeriodResponse period = periods.find(id, name);
        if (period == null) throw new InvalidSheetException("No such period.");
        if (!settings.allowed(id, "reopen", by))
            throw new InvalidSheetException("Your role may not reopen a period.");
        if (period.locked()) throw new InvalidSheetException("Period " + name + " is locked: it cannot be reopened.");
        if (!period.closed() && !period.soft()) throw new InvalidSheetException("Period " + name + " is not closed.");
        periods.reopen(id, name);
        audit.record("PERIOD_REOPENED sheet=" + id + " by=" + by + " period=" + name);
        response.send(new PeriodResponse(name, period.from(), period.to(), false, null, Map.of()));
    }
}
