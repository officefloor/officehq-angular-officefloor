package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Set a person's approver: a user name (blank clears it). That user may approve or reject the person's PENDING
 * claims as a steward may. Writes APPROVER_SET name=&lt;person&gt; user=&lt;user&gt;. A missing user, a viewer, an
 * archived sheet, an unknown person or a name over 200 characters is refused and nothing changes.
 */
public class SetPersonApprover {
    public void set(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody ApproverRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        long pid = Claims.id(personId, "No such person on this sheet.");
        String by = user == null ? "" : user.trim();
        if (by.isEmpty()) {
            throw new InvalidSheetException("Sign in to set an approver.");
        }
        String approver = request == null || request.user() == null ? "" : request.user().trim();
        if (approver.length() > 200) {
            throw new InvalidSheetException("An approver's name must be at most 200 characters.");
        }
        store.ensure(id);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        if (!store.setApprover(id, pid, approver.isEmpty() ? null : approver)) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        audit.record(AuditLines.line("APPROVER_SET", id, user,
                "name=" + store.personName(id, pid), "user=" + approver));
        sheet.set(SheetResponse.of(id, store));
    }
}
