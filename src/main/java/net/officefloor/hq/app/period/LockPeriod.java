package net.officefloor.hq.app.period;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Lock a period, by a steward only (a locked period cannot be reopened). A refused lock writes nothing. */
public class LockPeriod {
    public void lock(@PathVariable("sheetId") String sheetId, @RequestBody ClosePeriodRequest request,
            PeriodRepository periods, SettingRepository settings, Audit audit,
            ObjectResponse<PeriodResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        String name = request == null || request.name() == null ? "" : request.name().trim();
        periods.lockSheet(id);
        PeriodResponse period = periods.find(id, name);
        if (period == null) throw new InvalidSheetException("No such period.");
        if (!"steward".equals(settings.role(id, by)))
            throw new InvalidSheetException("Only a steward may lock a period.");
        if (period.locked()) throw new InvalidSheetException("Period " + name + " is already locked.");
        periods.setLocked(id, name, true);
        audit.record("PERIOD_LOCKED sheet=" + id + " by=" + by + " period=" + name);
        response.send(periods.findFull(id, name));
    }
}
