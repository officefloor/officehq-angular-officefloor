package net.officefloor.hq.app.setting;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the role as set. */
public class RespondWithRole {
    public void respond(@Val ValidRole role, ObjectResponse<RoleResponse> response) {
        response.send(new RoleResponse(role.user(), role.role()));
    }
}
