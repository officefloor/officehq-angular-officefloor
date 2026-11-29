package net.officefloor.hq.app.setting;

import java.util.Locale;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks a set of a role before anything is written: a signed-in user, a loaded sheet, a name, clerk or steward. */
public class ValidateRole {
    public void validate(@PathVariable("sheetId") String sheetId, @PathVariable("userName") String userName,
            @RequestBody RoleRequest request, SettingRepository repository, Out<ValidRole> role)
            throws InvalidSettingException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String name = userName == null ? "" : userName.trim();
        String r = request == null || request.role() == null ? "" : request.role().trim().toLowerCase(Locale.ROOT);
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidSettingException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidSettingException("Load the sheet first.");
        }
        if (name.isEmpty() || name.length() > 200 || name.contains(" ")) {
            throw new InvalidSettingException("Enter a user name without spaces.");
        }
        if (!r.equals(SettingRepository.CLERK) && !r.equals(SettingRepository.STEWARD)) {
            throw new InvalidSettingException("Choose a role of clerk or steward.");
        }
        role.set(new ValidRole(by, id, name, r));
    }
}
