package net.officefloor.hq.app.sheet;

import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/** Assign a role (clerk or steward) to a user name on a sheet. A blank name or another role is refused. */
public class ApplyRole {

    static final Set<String> ROLES = Set.of("clerk", "steward");

    public void apply(@PathVariable("sheetId") String sheetId, @RequestBody RoleRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        String name = request == null || request.user() == null ? "" : request.user().trim();
        if (name.isEmpty()) {
            throw new InvalidSheetException("A user name is required.");
        }
        if (name.length() > 200 || name.contains(" ")) {
            throw new InvalidSheetException("The user name must be one word of at most 200 characters.");
        }
        String role = request.role() == null ? "" : request.role().trim();
        if (!ROLES.contains(role)) {
            throw new InvalidSheetException("The role must be clerk or steward.");
        }
        store.ensure(id);
        store.setRole(id, name, role);
        audit.record(AuditLines.line("ROLE_SET", id, user, "user=" + name, "role=" + role));
        sheet.set(SheetResponse.of(id, store));
    }
}
