package net.officefloor.hq.app.settings;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** PUT /api/sheets/{sheetId}/roles: give a user name a role on the sheet (clerk, steward, viewer or restricted) and
 *  return the sheet's settings. */
public class SetRole {
    public void set(@PathVariable("sheetId") String sheetId, @RequestBody RoleRequest request,
            SheetStore sheets, SettingsStore store, Audit audit, ObjectResponse<Settings> response)
            throws InvalidSettingException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String name = request == null || request.name() == null ? "" : request.name().trim();
        String role = request == null || request.role() == null ? "" : request.role().trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidSettingException("Sign in first.");
        if (sheets.today(sheet) == null) throw new InvalidSettingException("Load the sheet first.");
        if (name.isEmpty()) throw new InvalidSettingException("Enter a user name.");
        if (name.length() > 200) throw new InvalidSettingException("A user name is at most 200 characters.");
        if (store.viewer(sheet, user)) throw new InvalidSettingException(Role.VIEWER_REFUSED);
        if (store.archived(sheet)) throw new InvalidSettingException(Role.ARCHIVED_REFUSED);
        if (!Role.known(role))
            throw new InvalidSettingException("Choose a role: clerk, steward, viewer or restricted.");
        store.setRole(sheet, name, role, user);
        audit.change("ROLE_SET", sheet, user, "user=" + name, "role=" + role);
        response.send(store.get(sheet));
    }
}
