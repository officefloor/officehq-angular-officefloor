package net.officefloor.hq.app.pool;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the pools on the sheet, in the order added, with their members, totals and balance (dated memberships as of the as-of date, when given). */
public class ListPools {
    public void list(@PathVariable("sheetId") String sheetId,
            @org.springframework.web.bind.annotation.RequestParam(value = "asOf", required = false) String asOf,
            PoolRepository repository,
            ObjectResponse<List<PoolResponse>> response) {
        response.send(repository.list(sheetId == null ? "" : sheetId.trim(),
                net.officefloor.hq.app.AsOfDate.parse(asOf)));
    }
}
