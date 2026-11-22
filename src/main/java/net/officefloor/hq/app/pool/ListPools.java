package net.officefloor.hq.app.pool;

import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The sheet's pools with their members, in the order added. */
public class ListPools {
    public void list(@PathVariable("sheetId") String sheetId, PoolRepository pools, SheetRepository sheets,
            ObjectResponse<List<PoolResponse>> response) {
        String sid = sheetId == null ? "" : sheetId.trim();
        LocalDate today = sheets.find(sid).map(Sheet::today).orElse(null);
        response.send(pools.list(sid).stream().map(p -> PoolResponse.from(p, today)).toList());
    }
}
