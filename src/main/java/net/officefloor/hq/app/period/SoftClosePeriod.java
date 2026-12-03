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
 * POST /api/sheets/{sheetId}/periods/{periodName}/soft-close: soft-close an open period (the roles that may
 * close one), fixing its due-total and each person's figure for it as they are now while claims dated in
 * it can still change; audit it and answer with it.
 */
public class SoftClosePeriod {
    public void softClose(@PathVariable("sheetId") String sheetId, @PathVariable("periodName") String periodName,
            PeriodStore store, PeriodCloser closer, SettingsStore settings,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<Period> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        if (!settings.allowed(sheet, by, "close")) {
            throw new InvalidSheetRequestException("Your role (" + settings.role(sheet, by) + ") may not close a period.");
        }
        Period period = store.lockForClose(sheet, periodName == null ? "" : periodName.trim(), true);
        Period closed = closer.close(sheet, period, true);
        audit.record("PERIOD_SOFT_CLOSED sheet=" + sheet + " by=" + by + " period=" + closed.name()
                + " total=" + closed.closedTotal());
        response.send(closed);
    }
}
