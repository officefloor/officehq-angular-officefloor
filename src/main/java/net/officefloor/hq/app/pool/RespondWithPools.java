package net.officefloor.hq.app.pool;

import java.util.List;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** The sheet's pools, after the one just added. */
public class RespondWithPools {
    public void respond(@Val PoolChange change, PoolRepository pools, ObjectResponse<List<PoolResponse>> response) {
        response.send(pools.list(change.sheetId()).stream().map(PoolResponse::from).toList());
    }
}
