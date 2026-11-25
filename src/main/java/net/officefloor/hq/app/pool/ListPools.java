package net.officefloor.hq.app.pool;

import java.util.List;
import net.officefloor.hq.app.statement.SheetHistory;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** GET /api/sheets/{sheetId}/pools: the sheet's pools, in the order added, with members and totals,
 *  and each member's cut at the end of every period ending on or before the sheet's today.
 *  As of a date, the cuts split the pot as it stood then. */
public class ListPools {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "asOf", required = false) String asOf,
            PoolCuts pools, ObjectResponse<List<Pool>> response) {
        String sheet = sheetId == null ? "" : sheetId.trim();
        response.send(pools.list(sheet, SheetHistory.asOfParam(asOf)));
    }
}
