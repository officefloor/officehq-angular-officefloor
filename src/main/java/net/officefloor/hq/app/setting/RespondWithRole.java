package net.officefloor.hq.app.setting;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithRole {
    public void respond(@Val RoleChange change, ObjectResponse<RoleResponse> response) {
        response.send(new RoleResponse(change.name(), change.role().label()));
    }
}
