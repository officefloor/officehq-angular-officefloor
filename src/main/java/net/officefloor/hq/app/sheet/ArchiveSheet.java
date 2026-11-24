package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** PUT /api/sheets/{sheetId}/archive: a steward archives the sheet; after that everything on it stays
 *  visible and every change is refused. Returns the sheet. */
public class ArchiveSheet {
    public void archive(@PathVariable("sheetId") String sheetId, @RequestBody ArchiveRequest request,
            SheetStore store, SettingsStore roles, Audit audit, ObjectResponse<Sheet> response)
            throws InvalidSheetException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (id.isEmpty() || id.length() > 200) throw new InvalidSheetException("Enter a sheet id.");
        if (by.isEmpty()) throw new InvalidSheetException("Sign in first.");
        if (store.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        if (roles.viewer(id, by)) throw new InvalidSheetException(Role.VIEWER_REFUSED);
        if (store.archived(id)) throw new InvalidSheetException("The sheet is archived already.");
        if (!Role.STEWARD.equals(roles.role(id, by)))
            throw new InvalidSheetException("Only a steward can archive the sheet.");
        if (!store.archive(id)) throw new InvalidSheetException("The sheet is archived already.");
        audit.change("SHEET_ARCHIVED", id, by);
        response.send(store.open(id, by));
    }
}
