package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * The steward who made the sheet's last rollover undoes it on the sheet-today it was made: the periods it
 * generated are removed and the opening balances it set are taken back, writing ROLLOVER_UNDONE
 * fy=&lt;old FY&gt;. No rollover to undo, a later sheet-today, anyone else, or a generated period that a claim
 * now belongs to is refused and writes nothing.
 */
public class UndoRollover {
    public void undo(@PathVariable("sheetId") String sheetId, @RequestBody RolloverUndoRequest request,
            SheetRepository sheets, PeriodRepository periods, RolloverLog log, Audit audit, SettingRepository settings,
            ObjectResponse<GeneratePeriodsResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        LocalDate today = sheets.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        if (!"steward".equals(settings.role(id, by)))
            throw new InvalidSheetException("Only a steward can undo a rollover.");
        periods.lockSheet(id);
        RolloverLog.Entry last = log.last(id);
        if (last == null) throw new InvalidSheetException("There is no rollover to undo.");
        if (!last.by().equals(by))
            throw new InvalidSheetException("Only " + last.by() + ", who made the rollover, can undo it.");
        if (!last.on().equals(today))
            throw new InvalidSheetException("A rollover can only be undone on the day it was made (" + last.on() + ").");
        List<String> made = log.periods(id);
        for (String name : made)
            if (periods.hasClaims(id, name))
                throw new InvalidSheetException("Period " + name + " has claims: the rollover cannot be undone.");
        for (RolloverLog.Opening o : log.openings(id))
            if (!made.contains(o.period())) periods.takeOpening(id, o.period(), o.personId(), o.amount());
        for (String name : made) periods.remove(id, name);
        log.undo(id, last);
        audit.record("ROLLOVER_UNDONE sheet=" + id + " by=" + by + " fy=FY" + last.year());
        response.send(new GeneratePeriodsResponse(made.size(), periods.list(id)));
    }
}
