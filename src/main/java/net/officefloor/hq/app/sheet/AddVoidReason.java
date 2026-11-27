package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Add a void reason (trimmed) to the sheet's list. A blank reason, or one already on the list, is refused and
 * nothing changes. Writes VOID_REASON_ADDED reason=. While the list is not empty, voiding a claim needs a reason
 * from it.
 */
public class AddVoidReason {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody VoidReasonRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        store.ensure(id);
        Archives.refuse(id, store);
        String by = user == null ? "" : user.trim();
        if ("viewer".equals(store.role(id, by))) {
            throw new InvalidSheetException("A viewer cannot add a void reason.");
        }
        String reason = request == null || request.reason() == null ? "" : request.reason().strip();
        if (reason.isEmpty()) {
            throw new InvalidSheetException("A reason is required.");
        }
        if (reason.length() > 200) {
            throw new InvalidSheetException("A reason must be at most 200 characters.");
        }
        if (!store.addVoidReason(id, reason)) {
            throw new InvalidSheetException("\"" + reason + "\" is already a void reason.");
        }
        audit.record(AuditLines.line("VOID_REASON_ADDED", id, by, "reason=" + reason));
        sheet.set(SheetResponse.of(id, store));
    }
}
