package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/archive: a steward archives the sheet, audited as SHEET_ARCHIVED; answer with
 * the sheet. Refused, writing nothing, for anyone else or a sheet already archived.
 */
public class ArchiveSheet {
    public void archive(@PathVariable("sheetId") String sheetId, SheetStore store, SettingsStore settings,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<SheetResponse> response) throws InvalidSheetRequestException {
        String id = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        if (!SettingsStore.STEWARD.equals(settings.role(id, by))) {
            throw new InvalidSheetRequestException("Only a steward can archive the sheet.");
        }
        if (!store.archive(id)) {
            throw new InvalidSheetRequestException("The sheet is already archived.");
        }
        audit.record("SHEET_ARCHIVED sheet=" + id + " by=" + by);
        response.send(new SheetResponse(id, store.today(id).toString(), true));
    }
}
