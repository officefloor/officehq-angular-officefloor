package net.officefloor.hq.app.settings;

import java.util.Locale;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/** PUT /api/sheets/{sheetId}/roles: assign a user name a role (clerk, steward, viewer or restricted), audit it and answer with the settings. */
public class SetRole {
    public void set(@PathVariable("sheetId") String sheetId, @RequestBody RoleRequest request, SettingsStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<Settings> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String name = request == null || request.user() == null ? "" : request.user().trim();
        if (name.isEmpty()) {
            throw new InvalidSheetRequestException("Enter a user name.");
        }
        String role = request.role() == null ? "" : request.role().trim().toLowerCase(Locale.ROOT);
        if (!SettingsStore.CLERK.equals(role) && !SettingsStore.STEWARD.equals(role)
                && !SettingsStore.VIEWER.equals(role) && !SettingsStore.RESTRICTED.equals(role)) {
            throw new InvalidSheetRequestException("Choose a role of clerk, steward, viewer or restricted.");
        }
        store.setRole(sheet, name, role);
        audit.record("ROLE_SET sheet=" + sheet + " by=" + SignedInUser.name(user) + " user=" + name + " role=" + role);
        response.send(store.load(sheet));
    }
}
