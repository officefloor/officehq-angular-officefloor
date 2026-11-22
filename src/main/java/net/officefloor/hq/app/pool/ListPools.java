package net.officefloor.hq.app.pool;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The sheet's pools with their members, in the order added. */
public class ListPools {
    public void list(@PathVariable("sheetId") String sheetId, PoolRepository pools, ObjectResponse<List<PoolResponse>> response) {
        response.send(pools.list(sheetId == null ? "" : sheetId.trim()).stream().map(PoolResponse::from).toList());
    }
}
