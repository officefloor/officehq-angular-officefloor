package net.officefloor.hq.app.setting;

import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the role; refuses a blank user name or a role other than clerk, steward, viewer or restricted. */
public class ValidateRole {
    private static final Set<String> ROLES = Set.of("clerk", "steward", "viewer", "restricted");

    public void validate(@RequestBody RoleRequest request, Out<RoleResponse> body) throws InvalidSettingException {
        String user = request == null || request.user() == null ? "" : request.user().trim();
        String role = request == null || request.role() == null ? "" : request.role().trim();
        if (user.isEmpty()) {
            throw new InvalidSettingException("The user name must not be blank.");
        }
        if (!ROLES.contains(role)) {
            throw new InvalidSettingException("The role must be clerk, steward, viewer or restricted.");
        }
        body.set(new RoleResponse(user, role));
    }
}
