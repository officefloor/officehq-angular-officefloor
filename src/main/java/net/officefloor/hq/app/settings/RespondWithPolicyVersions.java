package net.officefloor.hq.app.settings;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithPolicyVersions {
    public void respond(@Val PolicyVersionsResponse result, ObjectResponse<PolicyVersionsResponse> response) {
        response.send(result);
    }
}
