package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * A steward archives the sheet (SHEET_ARCHIVED). Anyone else, or a sheet already archived, is refused and nothing
 * changes.
 */
public class ArchiveSheet {
    public void archive(@PathVariable("sheetId") String sheetId,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        store.ensure(id);
        String by = user == null ? null : user.trim();
        if (by == null || by.isEmpty() || !"steward".equals(store.role(id, by))) {
            throw new InvalidSheetException("Only a steward can archive the sheet.");
        }
        Archives.refuse(id, store);
        store.archive(id);
        audit.record(AuditLines.line("SHEET_ARCHIVED", id, user));
        sheet.set(SheetResponse.of(id, store));
    }
}
