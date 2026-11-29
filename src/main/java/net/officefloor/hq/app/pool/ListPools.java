package net.officefloor.hq.app.pool;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the pools on the sheet, in the order added, with their members, totals and balance. */
public class ListPools {
    public void list(@PathVariable("sheetId") String sheetId, PoolRepository repository,
            ObjectResponse<List<PoolResponse>> response) {
        response.send(repository.list(sheetId == null ? "" : sheetId.trim()));
    }
}
