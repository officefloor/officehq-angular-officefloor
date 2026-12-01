package net.officefloor.hq.app.period;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;

/** Locking and unlocking a period: a steward only; locking a locked (or unlocking an unlocked) period is refused. */
final class PeriodLocking {

    private PeriodLocking() {
    }

    static PeriodResponse set(String sheetId, String name, String requestUser, boolean lock, SheetRepository sheets,
            PeriodRepository periods, SettingsRepository settings, Audit audit)
            throws SheetNotFoundException, InvalidPeriodException {
        String id = sheetId.trim();
        if (sheets.today(id).isEmpty()) {
            throw new SheetNotFoundException(id);
        }
        String user = requestUser.trim();
        PeriodResponse current = periods.lockByName(id, name)
                .orElseThrow(() -> new InvalidPeriodException("There is no period named " + name.trim() + "."));
        String role = settings.roleOf(id, user);
        if (!SettingsRepository.STEWARD.equals(role)) {
            throw new InvalidPeriodException("Your role (" + role + ") may not " + (lock ? "lock" : "unlock")
                    + " a period on this sheet; only a steward may.");
        }
        if (current.locked() == lock) {
            throw new InvalidPeriodException("The period " + current.name() + " is " + (lock ? "already locked" : "not locked") + ".");
        }
        periods.setLocked(id, current.name(), lock);
        audit.change(lock ? "PERIOD_LOCKED" : "PERIOD_UNLOCKED", id, user, "period=" + current.name());
        return current.withLocked(lock);
    }
}
