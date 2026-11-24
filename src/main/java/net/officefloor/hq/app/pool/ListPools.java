package net.officefloor.hq.app.pool;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}/pools: the sheet's pools, in the order added, with members and totals. */
public class ListPools {
    public void list(@PathVariable("sheetId") String sheetId, PoolStore store, ObjectResponse<List<Pool>> response) {
        response.send(store.list(sheetId == null ? "" : sheetId.trim()));
    }
}
