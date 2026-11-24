package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;

/** Shared rules for locking and unlocking a period. */
final class PeriodLocking {

    private PeriodLocking() {
    }

    static Period change(String name, Sheet sheet, PeriodRepository periods, SheetRoleRepository roles,
            HttpServletRequest http, boolean lock) throws PeriodNotFoundException, InvalidPeriodException {
        periods.lockSheet(sheet.getId());
        Period period = periods.findBySheetIdOrderByFromAsc(sheet.getId()).stream()
                .filter(p -> p.getName().equals(name.trim())).findFirst()
                .orElseThrow(() -> new PeriodNotFoundException("No such period on this sheet."));
        String role = roles.roleOf(sheet.getId(), Audit.user(http));
        if (!SheetRole.STEWARD.equals(role)) {
            throw new InvalidPeriodException("Only a steward may " + (lock ? "lock" : "unlock") + " a period.");
        }
        if (period.isLocked() == lock) {
            throw new InvalidPeriodException("The period " + period.getName() + " is "
                    + (lock ? "already locked." : "not locked."));
        }
        period.setLocked(lock);
        periods.save(period);
        return period;
    }
}
