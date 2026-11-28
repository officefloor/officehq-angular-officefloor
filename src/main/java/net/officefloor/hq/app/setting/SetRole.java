package net.officefloor.hq.app.setting;

import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Assign a user name a role on the sheet: clerk, steward or viewer (sees everything, changes nothing). A refused assignment writes nothing. */
public class SetRole {
    private static final Set<String> ROLES = Set.of("clerk", "steward", "viewer");

    public void set(@PathVariable("sheetId") String sheetId, @RequestBody RoleRequest request,
            SheetRepository sheets, SettingRepository settings, Audit audit,
            ObjectResponse<RoleResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        String user = request.user() == null ? "" : request.user().trim();
        if (user.isEmpty() || user.length() > 200 || user.contains(" "))
            throw new InvalidSheetException("Enter a user name (no spaces).");
        String role = request.role() == null ? "" : request.role().trim();
        if (!ROLES.contains(role)) throw new InvalidSheetException("Choose a role: clerk, steward or viewer.");
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        settings.setRole(id, user, role);
        audit.record("ROLE_SET sheet=" + id + " by=" + by + " user=" + user + " role=" + role);
        response.send(new RoleResponse(user, role));
    }
}
