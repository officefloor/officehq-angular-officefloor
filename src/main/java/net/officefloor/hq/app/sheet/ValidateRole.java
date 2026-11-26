package net.officefloor.hq.app.sheet;

import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a role assignment: a user name is given and the role is clerk, steward, viewer or restricted. */
public class ValidateRole {
    static final Set<String> ROLES = Set.of("clerk", "steward", "viewer", "restricted");
    /** The roles a permission may name: a viewer may take no action. */
    static final Set<String> ACTING_ROLES = Set.of("clerk", "steward");

    public void validate(@RequestBody RoleRequest request, Out<ValidRole> role) throws InvalidRoleException {
        String user = request == null || request.user() == null ? "" : request.user().trim();
        String r = request == null || request.role() == null ? "" : request.role().trim();
        if (user.isEmpty()) {
            throw new InvalidRoleException("Enter a user name");
        }
        if (!ROLES.contains(r)) {
            throw new InvalidRoleException("A role must be clerk, steward, viewer or restricted");
        }
        role.set(new ValidRole(user, r));
    }
}
