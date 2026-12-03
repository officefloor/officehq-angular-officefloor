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
 * POST /api/sheets/{sheetId}/periods/{periodName}/reopen: reopen a closed period (the roles the permission matrix allows; stewards by default), making its
 * due-total live again; audit it and answer with it.
 */
public class ReopenPeriod {
    public void reopen(@PathVariable("sheetId") String sheetId, @PathVariable("periodName") String periodName,
            PeriodStore store, SettingsStore settings,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<Period> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        if (!settings.allowed(sheet, by, "reopen")) {
            throw new InvalidSheetRequestException("Your role (" + settings.role(sheet, by) + ") may not reopen a period.");
        }
        Period period = store.lockForReopen(sheet, periodName == null ? "" : periodName.trim());
        Period reopened = store.reopen(sheet, period);
        audit.record("PERIOD_REOPENED sheet=" + sheet + " by=" + by + " period=" + reopened.name());
        response.send(reopened);
    }
}
