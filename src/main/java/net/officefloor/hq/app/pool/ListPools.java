package net.officefloor.hq.app.pool;

import java.util.List;
import net.officefloor.hq.app.history.AsOf;
import net.officefloor.hq.app.history.ChangeHistory;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** The sheet's pools with their members (as they stood at the end of the as-of date, when given). */
public class ListPools {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "asof", required = false) String asof, ChangeHistory history, PoolRepository pools,
            ObjectResponse<List<PoolResponse>> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        response.send(AsOf.read(history, id, asof, () -> pools.list(id), jdbc -> new PoolRepository(jdbc).list(id)));
    }
}
