package net.officefloor.hq.app.period;

import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * PUT /api/sheets/{sheetId}/periods/{name}: act on a period and return it. "close" fixes its
 * due-total; "soft-close" fixes its due-total and each person's figure while its claims can still
 * change (allowed to whoever may close); "reopen" makes a closed or soft-closed a closed period's due-total live again. Each is allowed
 * only to the roles the sheet's permission matrix gives it (by default: close any role, reopen a steward). "lock" and "unlock" (a steward only) lock a
 * period so it cannot be reopened, and unlock it.
 */
public class ChangePeriod {
    public void change(@PathVariable("sheetId") String sheetId, @PathVariable("name") String name,
            @RequestBody PeriodActionRequest request, SheetStore sheets, PeriodStore store, SettingsStore settings,
            PeriodCloser closer, Audit audit, ObjectResponse<Period> response) throws InvalidPeriodException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String period = name == null ? "" : name.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        String action = request == null || request.action() == null ? "" : request.action().trim();
        if (user.isEmpty()) throw new InvalidPeriodException("Sign in first.");
        if (settings.viewer(sheet, user)) throw new InvalidPeriodException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidPeriodException(Role.ARCHIVED_REFUSED);
        if (!"close".equals(action) && !"soft-close".equals(action) && !"reopen".equals(action)
                && !"lock".equals(action) && !"unlock".equals(action))
            throw new InvalidPeriodException("Unknown period action.");
        if (sheets.today(sheet) == null) throw new InvalidPeriodException("Load the sheet first.");
        Period p = store.find(sheet, period);
        if (p == null) throw new InvalidPeriodException("No such period on this sheet.");
        if ("lock".equals(action) || "unlock".equals(action)) {
            if (!Role.STEWARD.equals(settings.role(sheet, user)))
                throw new InvalidPeriodException("Only a steward can " + action + " a period.");
            boolean lock = "lock".equals(action);
            if (p.locked() == lock)
                throw new InvalidPeriodException(lock ? "The period is already locked." : "The period is not locked.");
            if (!store.setLocked(sheet, period, lock))
                throw new InvalidPeriodException("The period was changed by someone else; reload the sheet.");
            Period saved = store.find(sheet, period);
            audit.change(lock ? "PERIOD_LOCKED" : "PERIOD_UNLOCKED", sheet, user, "period=" + saved.name());
            response.send(saved);
            return;
        }
        String permission = "soft-close".equals(action) ? "close" : action;
        String refusal = settings.refusal(sheet, user, permission, action + " a period");
        if (refusal != null) throw new InvalidPeriodException(refusal);
        if ("close".equals(action)) {
            if (p.closed()) throw new InvalidPeriodException("The period is already closed.");
            Period saved = closer.close(sheet, p, user, false);
            if (saved == null)
                throw new InvalidPeriodException("The period was changed by someone else; reload the sheet.");
            response.send(saved);
        } else if ("soft-close".equals(action)) {
            if (p.closed() || p.soft()) throw new InvalidPeriodException("The period is already closed.");
            Period saved = closer.softClose(sheet, p, user);
            if (saved == null)
                throw new InvalidPeriodException("The period was changed by someone else; reload the sheet.");
            response.send(saved);
        } else {
            if (!p.closed() && !p.soft()) throw new InvalidPeriodException("The period is not closed.");
            if (p.locked()) throw new InvalidPeriodException("The period is locked; a steward must unlock it first.");
            if (!store.reopen(sheet, period))
                throw new InvalidPeriodException("The period was changed by someone else; reload the sheet.");
            Period saved = store.find(sheet, period);
            audit.change("PERIOD_REOPENED", sheet, user, "period=" + saved.name());
            response.send(saved);
        }
    }
}
