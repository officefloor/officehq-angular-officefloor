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
 * POST /api/sheets/{sheetId}/periods/{periodName}/close: close a period, fixing its due-total (the
 * figures of the claims dated in it counted by their status at its end) as it is now; audit it and answer with it.
 */
public class ClosePeriod {
    public void close(@PathVariable("sheetId") String sheetId, @PathVariable("periodName") String periodName,
            PeriodStore store, PeriodCloser closer, SettingsStore settings,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<Period> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        if (!settings.allowed(sheet, by, "close")) {
            throw new InvalidSheetRequestException("Your role (" + settings.role(sheet, by) + ") may not close a period.");
        }
        Period period = store.lockForClose(sheet, periodName == null ? "" : periodName.trim());
        Period closed = closer.close(sheet, period);
        audit.record("PERIOD_CLOSED sheet=" + sheet + " by=" + SignedInUser.name(user) + " period=" + closed.name()
                + " total=" + closed.closedTotal());
        response.send(closed);
    }
}
