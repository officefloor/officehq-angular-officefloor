package net.officefloor.hq.app.pool;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithPools {
    public void respond(@Val PoolsResponse pools, ObjectResponse<PoolsResponse> response) {
        response.send(pools);
    }
}
