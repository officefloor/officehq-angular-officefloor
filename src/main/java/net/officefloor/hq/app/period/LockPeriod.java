package net.officefloor.hq.app.period;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/periods/{periodName}/lock: lock a period (stewards only; a locked period
 * cannot be reopened); audit it and answer with it.
 */
public class LockPeriod {
    public void lock(@PathVariable("sheetId") String sheetId, @PathVariable("periodName") String periodName,
            PeriodStore store, SettingsStore settings,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<Period> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        if (!SettingsStore.STEWARD.equals(settings.role(sheet, by))) {
            throw new InvalidSheetRequestException("Only a steward may lock a period.");
        }
        Period period = store.lockForLocking(sheet, periodName == null ? "" : periodName.trim(), true);
        Period changed = store.setLocked(sheet, period, true);
        audit.record("PERIOD_LOCKED sheet=" + sheet + " by=" + by + " period=" + changed.name());
        response.send(changed);
    }
}
