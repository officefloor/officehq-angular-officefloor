package net.officefloor.hq.app.period;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/periods/rollover/undo: the steward who made the sheet's last rollover
 * undoes it on the same sheet-today it was made — the periods it generated are removed and the
 * opening balances it set are taken back (ROLLOVER_UNDONE fy=&lt;old FY&gt;). No rollover to undo
 * (none, or the last already undone), a later day, anyone else, or a generated period that a claim
 * now belongs to is refused.
 */
public class UndoRollover {

    public void undo(@PathVariable("sheetId") String sheetId, @RequestBody RolloverUndoRequest request,
            SheetStore sheets, PeriodStore store, Audit audit, SettingsStore settings,
            ObjectResponse<RolledOver> response) throws InvalidPeriodException {
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPeriodException("Sign in first.");
        String sheet = sheetId == null ? "" : sheetId.trim();
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidPeriodException("Load the sheet first.");
        if (settings.archived(sheet)) throw new InvalidPeriodException(Role.ARCHIVED_REFUSED);
        if (!Role.STEWARD.equals(settings.role(sheet, user)))
            throw new InvalidPeriodException("Only a steward can undo a rollover.");
        PeriodStore.Rollover last = store.lastRollover(sheet);
        if (last == null || last.undone()) throw new InvalidPeriodException("There is no rollover to undo.");
        if (!last.by().equals(user))
            throw new InvalidPeriodException("Only " + last.by() + ", who made the rollover, can undo it.");
        if (!last.on().equals(today))
            throw new InvalidPeriodException("A rollover can only be undone on the day it was made.");
        if (store.claimsInRolloverPeriods(sheet, last.id()) > 0)
            throw new InvalidPeriodException("A claim now belongs to a period the rollover made.");
        store.undoRollover(sheet, last.id());
        audit.change("ROLLOVER_UNDONE", sheet, user, "fy=" + last.fy());
        response.send(new RolledOver(0, store.list(sheet)));
    }
}
