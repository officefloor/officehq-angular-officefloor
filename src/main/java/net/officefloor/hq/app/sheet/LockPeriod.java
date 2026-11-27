package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * A steward locks a period of a sheet: a locked period cannot be reopened. Anyone else, an unknown period or one
 * already locked is refused and nothing changes.
 */
public class LockPeriod {
    public void lock(@PathVariable("sheetId") String sheetId, @PathVariable("name") String name,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        sheet.set(apply(sheetId, name, user, store, audit, true));
    }

    /** Lock (or unlock) the period, auditing PERIOD_LOCKED (or PERIOD_UNLOCKED); the sheet as it is after. */
    static SheetResponse apply(String sheetId, String name, String user, SheetStore store, Audit audit, boolean lock)
            throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String period = name == null ? "" : name.strip();
        store.ensure(id);
        Period now = store.periods(id).stream().filter(p -> p.name().equals(period)).findFirst().orElse(null);
        if (now == null) {
            throw new InvalidSheetException("No such period on this sheet.");
        }
        String by = user == null ? "" : user.strip();
        if (by.isEmpty() || !"steward".equals(store.role(id, by))) {
            throw new InvalidSheetException("Only a steward can " + (lock ? "lock" : "unlock") + " a period.");
        }
        if (!store.lockPeriod(id, period, lock)) {
            throw new InvalidSheetException(lock ? "The period is already locked." : "The period is not locked.");
        }
        audit.record(AuditLines.line(lock ? "PERIOD_LOCKED" : "PERIOD_UNLOCKED", id, user, "period=" + period));
        return SheetResponse.of(id, store);
    }
}
