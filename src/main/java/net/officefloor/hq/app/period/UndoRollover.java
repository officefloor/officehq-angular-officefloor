package net.officefloor.hq.app.period;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Undo the sheet's last rollover, by the steward who made it on the same sheet-today: the periods it generated are
 * removed and the opening balances it set are taken back; then ROLLOVER_UNDONE fy=FY<old>. No rollover to undo, a
 * later day, anyone else, or a generated period that a claim now belongs to is refused.
 */
public class UndoRollover {
    public void undo(@PathVariable("sheetId") String sheetId, @Val RolloverUndoRequest request, SheetRepository sheets,
            PeriodRepository periods, RolloverRepository rollovers, SettingsRepository settings, Audit audit,
            Out<PeriodsGenerated> result) throws SheetNotFoundException, InvalidPeriodException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        String user = request.user();
        String role = settings.roleOf(id, user);
        if (!SettingsRepository.STEWARD.equals(role)) {
            throw new InvalidPeriodException(
                    "Your role (" + role + ") may not undo a rollover on this sheet; only a steward may.");
        }
        periods.lockSheet(id);
        RolloverRepository.LastRollover last = rollovers.last(id)
                .orElseThrow(() -> new InvalidPeriodException("There is no rollover to undo."));
        if (!last.user().equals(user)) {
            throw new InvalidPeriodException("Only " + last.user() + ", who made the last rollover, may undo it.");
        }
        if (!last.madeOn().equals(today)) {
            throw new InvalidPeriodException("A rollover can be undone only on the day it was made (" + last.madeOn() + ").");
        }
        if (rollovers.claimsInGenerated(id) > 0) {
            throw new InvalidPeriodException("A claim now belongs to a period the rollover generated.");
        }
        rollovers.undo(id);
        audit.change("ROLLOVER_UNDONE", id, user, "fy=FY" + last.fy());
        result.set(new PeriodsGenerated(0, periods.list(id)));
    }
}
