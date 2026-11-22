package net.officefloor.hq.app.pool;

import java.util.List;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** The sheet's pools, after the member just added. */
public class RespondWithPoolsAfterMember {
    public void respond(@Val PoolMemberChange change, PoolRepository pools, ObjectResponse<List<PoolResponse>> response) {
        response.send(pools.list(change.sheetId()).stream().map(PoolResponse::from).toList());
    }
}
