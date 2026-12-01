package net.officefloor.hq.app.pool;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithPoolHistory {
    public void respond(@Val PoolHistoryResponse history, ObjectResponse<PoolHistoryResponse> response) {
        response.send(history);
    }
}
