package net.officefloor.hq.app.sheet;

import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a role assignment: a user name is given and the role is clerk or steward. */
public class ValidateRole {
    static final Set<String> ROLES = Set.of("clerk", "steward");

    public void validate(@RequestBody RoleRequest request, Out<ValidRole> role) throws InvalidRoleException {
        String user = request == null || request.user() == null ? "" : request.user().trim();
        String r = request == null || request.role() == null ? "" : request.role().trim();
        if (user.isEmpty()) {
            throw new InvalidRoleException("Enter a user name");
        }
        if (!ROLES.contains(r)) {
            throw new InvalidRoleException("A role must be clerk or steward");
        }
        role.set(new ValidRole(user, r));
    }
}
