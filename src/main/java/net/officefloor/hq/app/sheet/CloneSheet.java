package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * A steward clones the sheet to another id, which must never have been used. Refused, changing nothing, for anyone
 * but a steward or when the other sheet is already used. This sheet writes SHEET_CLONE_MADE with to=; the clone's
 * first line is SHEET_CLONED with from=, followed by a ROLLUP line for every person and its TOTALS.
 */
public class CloneSheet {
    public void cloneSheet(@PathVariable("sheetId") String sheetId, @RequestBody CloneRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        store.ensure(id);
        String by = user == null ? null : user.trim();
        if (by == null || by.isEmpty() || !"steward".equals(store.role(id, by))) {
            throw new InvalidSheetException("Only a steward can clone the sheet.");
        }
        if (request == null || request.to() == null || request.to().isBlank()) {
            throw new InvalidSheetException("Enter the id of the sheet to clone to.");
        }
        String to = SheetIds.check(request.to());
        if (!store.cloneSheet(id, to)) {
            throw new InvalidSheetException("The sheet " + to + " is already in use; a clone needs an unused id.");
        }
        audit.record(AuditLines.line("SHEET_CLONE_MADE", id, user, "to=" + to));
        audit.record(AuditLines.line("SHEET_CLONED", to, user, "from=" + id));
        Rollup.recordAll(to, user, store, audit);
        sheet.set(SheetResponse.of(id, store));
    }
}
