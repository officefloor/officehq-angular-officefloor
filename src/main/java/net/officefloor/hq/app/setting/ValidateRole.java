package net.officefloor.hq.app.setting;

import java.util.Locale;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the role assignment and check it before anything is loaded or written. */
public class ValidateRole {

    public void validate(@RequestBody RoleRequest request, Out<RoleInput> body) throws InvalidSettingException {
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) {
            throw new InvalidSettingException("Give the user name a role is for.");
        }
        String role = request.role() == null ? "" : request.role().trim().toLowerCase(Locale.ROOT);
        if (!SheetRole.CLERK.equals(role) && !SheetRole.STEWARD.equals(role) && !SheetRole.VIEWER.equals(role)
                && !SheetRole.RESTRICTED.equals(role)) {
            throw new InvalidSettingException("The role must be clerk, steward, viewer or restricted.");
        }
        body.set(new RoleInput(user, role));
    }
}
